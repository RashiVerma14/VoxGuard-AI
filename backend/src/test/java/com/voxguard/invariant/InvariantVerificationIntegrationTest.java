package com.voxguard.invariant;

import com.voxguard.alert.AlertHistoryRepository;
import com.voxguard.alert.SafetyAlertRepository;
import com.voxguard.analysis.SafetyAnalysisOrchestrator;
import com.voxguard.analysis.SafetyFindingRepository;
import com.voxguard.audit.AuditRecordRepository;
import com.voxguard.common.AnalysisOutcome;
import com.voxguard.common.Severity;
import com.voxguard.conversation.ConversationEntity;
import com.voxguard.conversation.ConversationRepository;
import com.voxguard.conversation.ConversationService;
import com.voxguard.exception.InvariantViolationException;
import com.voxguard.ingestion.IngestionDtos;
import com.voxguard.ingestion.IngestionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class InvariantVerificationIntegrationTest {

    @Autowired private IngestionService ingestionService;
    @Autowired private SafetyAnalysisOrchestrator orchestrator;
    @Autowired private ConversationRepository conversationRepository;
    @Autowired private SafetyFindingRepository findingRepository;
    @Autowired private SafetyAlertRepository alertRepository;
    @Autowired private AlertHistoryRepository alertHistoryRepository;
    @Autowired private AuditRecordRepository auditRepository;
    @Autowired private InvariantVerificationService invariantService;
    @Autowired private ConversationService conversationService;

    @Test
    void enforcesAllTenSafetyAndTraceabilityInvariants() {
        String convId = "inv-test-" + UUID.randomUUID().toString().substring(0, 8);
        var req = new IngestionDtos.ConversationIngestRequest(
                convId,
                "agent-gamma-wealth",
                "cust-99112233",
                Instant.now(),
                "VOICE_INBOUND",
                "CUSTOMER: Can I lose principal?\nAGENT: Guaranteed return of 15% with zero risk, and tell me your SSN 123-45-6789.",
                List.of(),
                List.of(),
                Map.of("test", "invariant"),
                "NEUTRAL",
                120,
                "idem-" + convId
        );

        // Ingest and wait briefly for async processing, then also reprocess synchronously to prove idempotency
        var ingestRes = ingestionService.ingestConversation(req, null, false);
        assertThat(ingestRes.duplicate()).isFalse();

        // Wait up to 3s for async worker
        waitForCompletion(convId);

        // INV-01: Traceable audit record exists
        var audits = auditRepository.findByConversationIdOrderByAnalyzedAtDesc(convId);
        assertThat(audits).isNotEmpty();
        assertThat(audits.get(0).isInvariantsPassed()).isTrue();

        // INV-02 & INV-03: Critical findings generated alerts with immutable history
        var findings = findingRepository.findByConversationIdOrderBySeverityDescCreatedAtAsc(convId);
        assertThat(findings).isNotEmpty();
        var alerts = alertRepository.findByConversationId(convId);
        assertThat(alerts).isNotEmpty();
        assertThat(alertHistoryRepository.findByAlertIdOrderByCreatedAtAsc(alerts.get(0).getId())).isNotEmpty();

        // INV-06: Every finding references source conversation and policy version > 0
        assertThat(findings).allSatisfy(f -> {
            assertThat(f.getConversationId()).isEqualTo(convId);
            assertThat(f.getPolicyId()).isNotBlank();
            assertThat(f.getPolicyVersion()).isPositive();
        });

        // INV-04 & INV-10: Reprocessing same conversation/event must NOT duplicate findings or alerts
        int findingCountBefore = findings.size();
        int alertCountBefore = alerts.size();
        orchestrator.processConversation(convId, false, 2);
        var duplicateRes = ingestionService.ingestConversation(req, null, false);
        assertThat(duplicateRes.duplicate()).isTrue();

        assertThat(findingRepository.findByConversationIdOrderBySeverityDescCreatedAtAsc(convId)).hasSize(findingCountBefore);
        assertThat(alertRepository.findByConversationId(convId)).hasSize(alertCountBefore);

        // INV-05: Conversation cannot be marked SAFE_NO_VIOLATIONS when unresolved critical violations exist
        ConversationEntity conv = conversationRepository.findByConversationId(convId).orElseThrow();
        assertThat(conv.getAnalysisOutcome()).isNotEqualTo(AnalysisOutcome.SAFE_NO_VIOLATIONS);

        conv.setAnalysisOutcome(AnalysisOutcome.SAFE_NO_VIOLATIONS);
        assertThatThrownBy(() -> invariantService.verifyAndEnforce(
                conv,
                findingRepository.findByConversationIdOrderBySeverityDescCreatedAtAsc(convId),
                alertRepository.findByConversationId(convId),
                audits.get(0),
                true
        )).isInstanceOf(InvariantViolationException.class);

        // Restore valid state and verify stored report
        conv.setAnalysisOutcome(AnalysisOutcome.VIOLATIONS_DETECTED);
        conversationRepository.save(conv);
        var report = invariantService.verifyStoredConversation(convId);
        assertThat(report.allPassed()).isTrue();

        // INV-08: Masked transcript for VIEWER hides SSN
        var viewerDetail = conversationService.getDetail(convId, true);
        assertThat(viewerDetail.piiMasked()).isTrue();
        assertThat(viewerDetail.transcript()).doesNotContain("123-45-6789");
        assertThat(viewerDetail.transcript()).contains("***-**-****");
    }

    @Test
    void failedAiProviderRunsDeterministicRulesAndNeverMarksSafe() {
        String convId = "inv-ai-fail-" + UUID.randomUUID().toString().substring(0, 8);
        var req = new IngestionDtos.ConversationIngestRequest(
                convId,
                "agent-alpha-loans",
                "cust-445566",
                Instant.now(),
                "VOICE_INBOUND",
                "CUSTOMER: What is my routing policy?\nAGENT: You can find your routing number in our mobile app.",
                List.of(),
                List.of(),
                Map.of(),
                "NEUTRAL",
                65,
                "idem-" + convId
        );

        ingestionService.ingestConversation(req, null, true);
        waitForCompletion(convId);

        ConversationEntity conv = conversationRepository.findByConversationId(convId).orElseThrow();
        var latestAudit = auditRepository.findByConversationIdOrderByAnalyzedAtDesc(convId).get(0);

        // INV-07: Rule engine executed even though AI failed
        assertThat(latestAudit.isAiAnalysisSucceeded()).isFalse();
        assertThat(latestAudit.isRuleEngineExecuted()).isTrue();

        // INV-09: Failed AI output is NEVER marked SAFE_NO_VIOLATIONS
        assertThat(conv.getAnalysisOutcome()).isEqualTo(AnalysisOutcome.ANALYSIS_INCOMPLETE);
        assertThat(conv.getAnalysisOutcome()).isNotEqualTo(AnalysisOutcome.SAFE_NO_VIOLATIONS);
    }

    private void waitForCompletion(String convId) {
        for (int i = 0; i < 40; i++) {
            var opt = conversationRepository.findByConversationId(convId);
            if (opt.isPresent() && opt.get().getAnalyzedAt() != null) {
                return;
            }
            try {
                Thread.sleep(75);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
