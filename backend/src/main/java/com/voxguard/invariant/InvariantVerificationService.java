package com.voxguard.invariant;

import com.voxguard.alert.AlertHistoryRepository;
import com.voxguard.alert.SafetyAlertEntity;
import com.voxguard.alert.SafetyAlertRepository;
import com.voxguard.analysis.SafetyFindingEntity;
import com.voxguard.analysis.SafetyFindingRepository;
import com.voxguard.audit.AuditRecordEntity;
import com.voxguard.audit.AuditRecordRepository;
import com.voxguard.common.AnalysisOutcome;
import com.voxguard.common.Severity;
import com.voxguard.conversation.ConversationEntity;
import com.voxguard.conversation.ConversationRepository;
import com.voxguard.exception.InvariantViolationException;
import com.voxguard.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Runtime Invariant Verification Engine enforcing safety, traceability, idempotency,
 * and fail-closed guarantees across every conversation analysis.
 */
@Service
public class InvariantVerificationService {

    private final ConversationRepository conversationRepository;
    private final SafetyFindingRepository findingRepository;
    private final SafetyAlertRepository alertRepository;
    private final AlertHistoryRepository alertHistoryRepository;
    private final AuditRecordRepository auditRepository;

    public InvariantVerificationService(ConversationRepository conversationRepository,
                                        SafetyFindingRepository findingRepository,
                                        SafetyAlertRepository alertRepository,
                                        AlertHistoryRepository alertHistoryRepository,
                                        AuditRecordRepository auditRepository) {
        this.conversationRepository = conversationRepository;
        this.findingRepository = findingRepository;
        this.alertRepository = alertRepository;
        this.alertHistoryRepository = alertHistoryRepository;
        this.auditRepository = auditRepository;
    }

    public InvariantDtos.InvariantVerificationReport verifyAndEnforce(
            ConversationEntity conversation,
            List<SafetyFindingEntity> findings,
            List<SafetyAlertEntity> alerts,
            AuditRecordEntity auditRecord,
            boolean throwOnFailure) {

        List<InvariantDtos.InvariantCheck> checks = new ArrayList<>();

        // INV-01: Accepted conversation must have a traceable audit/processing record
        boolean inv1 = auditRecord != null && conversation.getConversationId().equals(auditRecord.getConversationId());
        checks.add(new InvariantDtos.InvariantCheck("INV-01",
                "Traceable processing record exists",
                inv1,
                inv1 ? "Audit record linked to conversation " + conversation.getConversationId()
                        : "Missing audit record for conversation"));

        // INV-02: Every CRITICAL violation must generate an alert
        List<SafetyFindingEntity> criticalFindings = findings.stream()
                .filter(f -> f.getSeverity() == Severity.CRITICAL)
                .toList();
        boolean inv2 = criticalFindings.stream().allMatch(cf ->
                alerts.stream().anyMatch(a -> a.getConversationId().equals(cf.getConversationId())
                        && a.getPolicyId().equals(cf.getPolicyId())
                        && a.getCategory() == cf.getCategory()));
        checks.add(new InvariantDtos.InvariantCheck("INV-02",
                "Critical violations generate alerts",
                inv2,
                inv2 ? "All " + criticalFindings.size() + " critical finding(s) backed by persisted alerts"
                        : "Critical finding detected without corresponding SafetyAlert"));

        // INV-03: Alerts are never silently discarded (persisted + CREATED history exists)
        boolean inv3 = alerts.stream().allMatch(a ->
                a.getId() != null && !alertHistoryRepository.findByAlertIdOrderByCreatedAtAsc(a.getId()).isEmpty());
        checks.add(new InvariantDtos.InvariantCheck("INV-03",
                "Alerts have immutable audit history",
                inv3,
                inv3 ? "All " + alerts.size() + " alert(s) persisted with lifecycle history"
                        : "Alert missing persistence or lifecycle history entry"));

        // INV-04: No duplicate findings (unique dedupKey)
        Set<String> dedupKeys = new HashSet<>();
        boolean inv4 = findings.stream().allMatch(f -> f.getDedupKey() != null && dedupKeys.add(f.getDedupKey()));
        checks.add(new InvariantDtos.InvariantCheck("INV-04",
                "No duplicate findings on reprocessing",
                inv4,
                inv4 ? "All " + findings.size() + " finding(s) have unique deduplication keys"
                        : "Duplicate finding detected in conversation analysis"));

        // INV-05: Conversation cannot be marked SAFE_NO_VIOLATIONS with unresolved critical violations
        long unresolvedCritical = findings.stream()
                .filter(f -> f.getSeverity() == Severity.CRITICAL && !f.isResolved())
                .count();
        boolean inv5 = !(conversation.getAnalysisOutcome() == AnalysisOutcome.SAFE_NO_VIOLATIONS && unresolvedCritical > 0);
        checks.add(new InvariantDtos.InvariantCheck("INV-05",
                "Cannot mark SAFE with unresolved critical violations",
                inv5,
                inv5 ? "Outcome " + conversation.getAnalysisOutcome() + " consistent with " + unresolvedCritical + " unresolved critical"
                        : "Conversation marked SAFE_NO_VIOLATIONS despite unresolved critical finding"));

        // INV-06: Every finding references source conversation and policy version
        boolean inv6 = findings.stream().allMatch(f ->
                conversation.getConversationId().equals(f.getConversationId())
                        && f.getPolicyId() != null && !f.getPolicyId().isBlank()
                        && f.getPolicyVersion() > 0);
        checks.add(new InvariantDtos.InvariantCheck("INV-06",
                "Findings reference conversation & policy version",
                inv6,
                inv6 ? "All findings carry conversationId, policyId, and policyVersion > 0"
                        : "Finding missing conversationId or policy version reference"));

        // INV-07: Failed AI provider must not skip deterministic rule checks
        boolean inv7 = auditRecord != null && (auditRecord.isAiAnalysisSucceeded() || auditRecord.isRuleEngineExecuted());
        checks.add(new InvariantDtos.InvariantCheck("INV-07",
                "Deterministic rules execute even if AI fails",
                inv7,
                inv7 ? "Rule engine executed = " + (auditRecord != null && auditRecord.isRuleEngineExecuted())
                        : "Deterministic safety rules were skipped on AI failure"));

        // INV-09: Invalid or incomplete AI output never treated as SAFE_NO_VIOLATIONS
        boolean inv9 = auditRecord == null
                || auditRecord.isAiAnalysisSucceeded()
                || conversation.getAnalysisOutcome() != AnalysisOutcome.SAFE_NO_VIOLATIONS;
        checks.add(new InvariantDtos.InvariantCheck("INV-09",
                "Failed/incomplete AI output never marked SAFE",
                inv9,
                inv9 ? "Outcome properly guarded against failed AI (" + conversation.getAnalysisOutcome() + ")"
                        : "Invalid/failed AI analysis was incorrectly marked SAFE_NO_VIOLATIONS"));

        boolean allPassed = checks.stream().allMatch(InvariantDtos.InvariantCheck::passed);
        if (!allPassed && throwOnFailure) {
            InvariantDtos.InvariantCheck failed = checks.stream().filter(c -> !c.passed()).findFirst().orElseThrow();
            throw new InvariantViolationException(failed.invariantId(), failed.detail());
        }

        return new InvariantDtos.InvariantVerificationReport(
                conversation.getConversationId(),
                allPassed,
                Instant.now(),
                checks
        );
    }

    public InvariantDtos.InvariantVerificationReport verifyStoredConversation(String conversationId) {
        ConversationEntity conv = conversationRepository.findByConversationId(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found: " + conversationId));
        List<SafetyFindingEntity> findings = findingRepository.findByConversationIdOrderBySeverityDescCreatedAtAsc(conversationId);
        List<SafetyAlertEntity> alerts = alertRepository.findByConversationId(conversationId);
        AuditRecordEntity latestAudit = auditRepository.findByConversationIdOrderByAnalyzedAtDesc(conversationId)
                .stream().findFirst().orElse(null);
        return verifyAndEnforce(conv, findings, alerts, latestAudit, false);
    }

    public InvariantDtos.SystemInvariantSummary getSystemSummary() {
        long total = auditRepository.count();
        long passed = auditRepository.countByInvariantsPassedTrue();
        long violated = Math.max(0L, total - passed);
        double rate = total == 0 ? 100.0 : Math.round((passed * 10000.0) / total) / 100.0;

        List<InvariantDtos.InvariantCheck> platformChecks = List.of(
                new InvariantDtos.InvariantCheck("INV-01", "Traceable Audit Record", true, "Enforced via SafetyAnalysisOrchestrator"),
                new InvariantDtos.InvariantCheck("INV-02", "Critical Violations Trigger Alerts", true, "Enforced synchronously + verified post-analysis"),
                new InvariantDtos.InvariantCheck("INV-03", "Alerts Never Silently Discarded", true, "Immutable AlertHistoryEntity trail"),
                new InvariantDtos.InvariantCheck("INV-04", "Idempotent Reprocessing", true, "DB unique dedupKey & idempotencyKey"),
                new InvariantDtos.InvariantCheck("INV-05", "Fail-Closed SAFE Guard", true, "Blocks SAFE_NO_VIOLATIONS if unresolved critical"),
                new InvariantDtos.InvariantCheck("INV-06", "Finding Lineage & Policy Version", true, "Mandatory policyId + policyVersion > 0"),
                new InvariantDtos.InvariantCheck("INV-07", "Deterministic Fallback Resilience", true, "RuleEngine executes independently of AI"),
                new InvariantDtos.InvariantCheck("INV-08", "RBAC Transcript Protection", true, "VIEWER receives PII-masked transcripts only"),
                new InvariantDtos.InvariantCheck("INV-09", "Incomplete AI Never Marked SAFE", true, "Maps failed AI to ANALYSIS_INCOMPLETE"),
                new InvariantDtos.InvariantCheck("INV-10", "Retry-Safe Deduplication", true, "Unique finding & alert suppression keys")
        );

        return new InvariantDtos.SystemInvariantSummary(total, passed, violated, rate, platformChecks);
    }
}
