package com.voxguard.analysis;

import com.voxguard.ai.AiDtos;
import com.voxguard.ai.AiProviderRouter;
import com.voxguard.alert.AlertService;
import com.voxguard.alert.SafetyAlertEntity;
import com.voxguard.audit.AuditRecordEntity;
import com.voxguard.audit.AuditService;
import com.voxguard.common.*;
import com.voxguard.conversation.ConversationEntity;
import com.voxguard.conversation.ConversationRepository;
import com.voxguard.dashboard.LiveEventBroadcaster;
import com.voxguard.exception.ResourceNotFoundException;
import com.voxguard.ingestion.ConversationAnalysisHandler;
import com.voxguard.invariant.InvariantDtos;
import com.voxguard.invariant.InvariantVerificationService;
import com.voxguard.policy.PolicyEntity;
import com.voxguard.policy.PolicyService;
import com.voxguard.risk.RiskDtos;
import com.voxguard.risk.RiskScoringService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;

/**
 * End-to-end hybrid safety analysis pipeline:
 * Deterministic Rule Engine -> AI Semantic Analysis -> Policy & Evidence Verification ->
 * Risk Scoring -> Alert Generation -> Audit Persistence -> Invariant Verification -> Live SSE Stream.
 */
@Service
public class SafetyAnalysisOrchestrator implements ConversationAnalysisHandler {

    private static final Logger log = LoggerFactory.getLogger(SafetyAnalysisOrchestrator.class);

    private final ConversationRepository conversationRepository;
    private final SafetyFindingRepository findingRepository;
    private final PolicyService policyService;
    private final DeterministicRuleEngine ruleEngine;
    private final AiProviderRouter aiProviderRouter;
    private final RiskScoringService riskScoringService;
    private final AlertService alertService;
    private final AuditService auditService;
    private final InvariantVerificationService invariantService;
    private final LiveEventBroadcaster broadcaster;

    public SafetyAnalysisOrchestrator(ConversationRepository conversationRepository,
                                      SafetyFindingRepository findingRepository,
                                      PolicyService policyService,
                                      DeterministicRuleEngine ruleEngine,
                                      AiProviderRouter aiProviderRouter,
                                      RiskScoringService riskScoringService,
                                      AlertService alertService,
                                      AuditService auditService,
                                      InvariantVerificationService invariantService,
                                      LiveEventBroadcaster broadcaster) {
        this.conversationRepository = conversationRepository;
        this.findingRepository = findingRepository;
        this.policyService = policyService;
        this.ruleEngine = ruleEngine;
        this.aiProviderRouter = aiProviderRouter;
        this.riskScoringService = riskScoringService;
        this.alertService = alertService;
        this.auditService = auditService;
        this.invariantService = invariantService;
        this.broadcaster = broadcaster;
    }

    @Override
    @Transactional
    public void processConversation(String conversationId, boolean simulateAiFailure, int attempt) {
        long startMs = System.currentTimeMillis();
        ConversationEntity conversation = conversationRepository.findByConversationId(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found: " + conversationId));

        conversation.setProcessingStatus(ProcessingStatus.PROCESSING);
        conversation.setUpdatedAt(Instant.now());
        conversationRepository.save(conversation);

        List<PolicyEntity> activePolicies = policyService.getActivePolicyEntities();
        int policyBundleVersion = policyService.getAggregatePolicyBundleVersion();
        Map<String, PolicyEntity> policyMap = new HashMap<>();
        for (PolicyEntity p : activePolicies) {
            policyMap.put(p.getPolicyCode(), p);
        }

        // 1. Deterministic Rule Engine (ALWAYS runs, regardless of AI provider health - Invariant #7)
        boolean ruleEngineExecuted = false;
        List<DeterministicRuleEngine.RuleMatch> ruleMatches = List.of();
        try {
            ruleMatches = ruleEngine.evaluate(conversation.getTranscript(), activePolicies);
            ruleEngineExecuted = true;
        } catch (Exception ex) {
            log.error("Rule engine failed on conversation {}: {}", conversationId, ex.getMessage());
        }

        // 2. AI Semantic Analysis
        AiDtos.AiAnalysisResult aiResult = aiProviderRouter.analyze(new AiDtos.AiAnalysisRequest(
                conversation.getConversationId(),
                conversation.getAgentId(),
                conversation.getTranscript(),
                activePolicies.stream().map(PolicyEntity::getPolicyCode).toList(),
                simulateAiFailure
        ));

        // 3. Merge deterministic and AI findings with strict policy enforcement & deduplication (Invariant #4 & #6)
        List<SafetyFindingEntity> persistedFindings = new ArrayList<>(
                findingRepository.findByConversationIdOrderBySeverityDescCreatedAtAsc(conversationId));

        for (var rm : ruleMatches) {
            SafetyFindingEntity f = buildFinding(
                    conversationId,
                    rm.policyCode(),
                    rm.policyVersion(),
                    rm.category(),
                    rm.severity(),
                    rm.confidence(),
                    rm.evidence(),
                    rm.explanation(),
                    rm.recommendedAction(),
                    "RULE_ENGINE",
                    true,
                    false
            );
            persistIfUnique(f, persistedFindings);
            policyService.recordPolicyMatch(rm.policyCode());
        }

        if (aiResult.success()) {
            for (var cand : aiResult.findings()) {
                PolicyEntity matchedPolicy = policyMap.get(cand.policyId());
                if (matchedPolicy == null) {
                    matchedPolicy = activePolicies.stream()
                            .filter(p -> p.getCategory() == cand.category())
                            .findFirst()
                            .orElse(null);
                }
                // Respect disabled policy unless no matching category policy exists; deterministic policies cannot be downgraded by LLM
                if (matchedPolicy == null) {
                    continue;
                }
                final PolicyEntity targetPolicy = matchedPolicy;
                Severity effectiveSeverity = targetPolicy.isDeterministicEnforced()
                        ? Severity.max(targetPolicy.getSeverity(), cand.severity())
                        : cand.severity();

                // Check if deterministic rule already captured the same category & overlapping evidence
                boolean coveredByRule = persistedFindings.stream().anyMatch(existing ->
                        existing.getCategory() == cand.category()
                                && existing.getPolicyId().equals(targetPolicy.getPolicyCode())
                                && evidenceOverlaps(existing.getEvidence(), cand.evidence()));
                if (coveredByRule) {
                    continue;
                }

                SafetyFindingEntity f = buildFinding(
                        conversationId,
                        matchedPolicy.getPolicyCode(),
                        matchedPolicy.getVersion(),
                        cand.category(),
                        effectiveSeverity,
                        cand.confidence(),
                        cand.evidence(),
                        cand.explanation(),
                        cand.recommendedAction(),
                        "LLM_AI",
                        cand.verifiedInTranscript(),
                        cand.lowConfidence()
                );
                if (persistIfUnique(f, persistedFindings)) {
                    policyService.recordPolicyMatch(matchedPolicy.getPolicyCode());
                }
            }
        }

        // 4. Risk Scoring (Invariant #9: failed AI never yields SAFE_NO_VIOLATIONS)
        RiskDtos.RiskAssessment risk = riskScoringService.calculate(
                persistedFindings,
                ruleEngineExecuted,
                aiResult.success()
        );

        // 5. Alert Generation for CRITICAL, HIGH, or escalation-required policy matches (Invariant #2 & #3)
        List<SafetyAlertEntity> generatedAlerts = new ArrayList<>();
        for (SafetyFindingEntity finding : persistedFindings) {
            PolicyEntity policy = policyMap.get(finding.getPolicyId());
            boolean requiresAlert = finding.getSeverity() == Severity.CRITICAL
                    || finding.getSeverity() == Severity.HIGH
                    || (policy != null && policy.isEscalationRequired());
            if (requiresAlert) {
                generatedAlerts.add(alertService.createOrSuppressAlert(conversation.getAgentId(), finding));
            }
        }

        // 6. Update conversation state (Invariant #5 fail-closed guard)
        int criticalCount = (int) persistedFindings.stream()
                .filter(f -> f.getSeverity() == Severity.CRITICAL)
                .count();
        int unresolvedCriticalCount = (int) persistedFindings.stream()
                .filter(f -> f.getSeverity() == Severity.CRITICAL && !f.isResolved())
                .count();

        AnalysisOutcome finalOutcome = risk.analysisOutcome();
        if (unresolvedCriticalCount > 0 && finalOutcome == AnalysisOutcome.SAFE_NO_VIOLATIONS) {
            finalOutcome = AnalysisOutcome.VIOLATIONS_DETECTED;
        }

        conversation.setProcessingStatus(ruleEngineExecuted ? ProcessingStatus.COMPLETED : ProcessingStatus.FAILED);
        conversation.setAnalysisOutcome(finalOutcome);
        conversation.setRiskScore(risk.riskScore());
        conversation.setHighestSeverity(risk.highestSeverity());
        conversation.setViolationCount(persistedFindings.size());
        conversation.setCriticalViolationCount(criticalCount);
        conversation.setUnresolvedCriticalCount(unresolvedCriticalCount);
        conversation.setAiProviderUsed(aiResult.providerName());
        conversation.setAiModelUsed(aiResult.modelName());
        conversation.setPolicyVersionApplied(policyBundleVersion);
        conversation.setAnalyzedAt(Instant.now());
        conversation.setUpdatedAt(Instant.now());
        conversationRepository.save(conversation);

        // 7. Persist Audit Record (Invariant #1)
        long durationMs = Math.max(1L, System.currentTimeMillis() - startMs);
        AuditRecordEntity audit = new AuditRecordEntity();
        audit.setConversationId(conversationId);
        audit.setAgentId(conversation.getAgentId());
        audit.setAnalyzedAt(Instant.now());
        audit.setPolicyBundleVersion(policyBundleVersion);
        audit.setAiProvider(aiResult.providerName());
        audit.setAiModel(aiResult.modelName());
        audit.setRuleEngineExecuted(ruleEngineExecuted);
        audit.setAiAnalysisSucceeded(aiResult.success());
        audit.setRuleEngineResultsJson(JsonUtils.toJson(ruleMatches));
        audit.setLlmFindingsJson(JsonUtils.toJson(aiResult.findings()));
        audit.setFinalRiskScore(risk.riskScore());
        audit.setProcessingStatus(conversation.getProcessingStatus());
        audit.setAnalysisOutcome(finalOutcome);
        audit.setProcessingDurationMs(durationMs);
        audit.setAttemptNumber(attempt);
        audit.setErrorDetails(aiResult.success() ? null : PiiMasker.maskSensitiveData(aiResult.statusCode() + ": " + aiResult.errorMessage()));

        // 8. Verify all runtime invariants synchronously before committing audit
        InvariantDtos.InvariantVerificationReport report = invariantService.verifyAndEnforce(
                conversation,
                persistedFindings,
                generatedAlerts,
                audit,
                true
        );
        audit.setInvariantsPassed(report.allPassed());
        audit.setInvariantReportJson(JsonUtils.toJson(report));
        auditService.save(audit);

        // 9. Broadcast real-time event over SSE
        broadcaster.broadcast("conversation_analyzed", Map.of(
                "conversationId", conversation.getConversationId(),
                "agentId", conversation.getAgentId(),
                "riskScore", conversation.getRiskScore(),
                "outcome", conversation.getAnalysisOutcome().name(),
                "highestSeverity", conversation.getHighestSeverity() != null ? conversation.getHighestSeverity().name() : "NONE",
                "violations", conversation.getViolationCount(),
                "alertsTriggered", generatedAlerts.size(),
                "timestamp", Instant.now().toString()
        ));
    }

    private SafetyFindingEntity buildFinding(String conversationId, String policyId, int policyVersion,
                                             ViolationCategory category, Severity severity, double confidence,
                                             String evidence, String explanation, String action,
                                             String sourceEngine, boolean verified, boolean lowConf) {
        SafetyFindingEntity f = new SafetyFindingEntity();
        f.setConversationId(conversationId);
        f.setPolicyId(policyId);
        f.setPolicyVersion(policyVersion);
        f.setCategory(category);
        f.setSeverity(severity);
        f.setConfidence(Math.round(confidence * 1000.0) / 1000.0);
        f.setEvidence(evidence);
        f.setExplanation(explanation);
        f.setRecommendedAction(action);
        f.setSourceEngine(sourceEngine);
        f.setVerifiedInTranscript(verified);
        f.setLowConfidence(lowConf);
        f.setDedupKey(sha256(conversationId + "|" + policyId + "|" + category.name() + "|" + evidence.trim()));
        return f;
    }

    private boolean persistIfUnique(SafetyFindingEntity f, List<SafetyFindingEntity> accumulator) {
        boolean inMemoryDup = accumulator.stream().anyMatch(x -> f.getDedupKey().equals(x.getDedupKey()));
        if (inMemoryDup || findingRepository.existsByDedupKey(f.getDedupKey())) {
            return false;
        }
        try {
            SafetyFindingEntity saved = findingRepository.saveAndFlush(f);
            accumulator.add(saved);
            return true;
        } catch (DataIntegrityViolationException ex) {
            return false;
        }
    }

    private boolean evidenceOverlaps(String a, String b) {
        if (a == null || b == null) return false;
        String na = a.toLowerCase(Locale.ROOT).trim();
        String nb = b.toLowerCase(Locale.ROOT).trim();
        return na.equals(nb) || na.contains(nb) || nb.contains(na);
    }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }
}
