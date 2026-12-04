package com.voxguard.conversation;

import com.voxguard.common.AnalysisOutcome;
import com.voxguard.common.ProcessingStatus;
import com.voxguard.common.Severity;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class ConversationDtos {

    private ConversationDtos() {
    }

    public record ConversationSummary(
            String conversationId,
            String agentId,
            String customerRef,
            Instant timestamp,
            String channel,
            String sentiment,
            Integer durationSeconds,
            ProcessingStatus processingStatus,
            AnalysisOutcome analysisOutcome,
            double riskScore,
            Severity highestSeverity,
            int violationCount,
            int criticalViolationCount,
            String aiProviderUsed,
            Integer policyVersionApplied,
            Instant analyzedAt
    ) {
    }

    public record FindingSummary(
            String id,
            String category,
            Severity severity,
            double confidence,
            String evidence,
            String explanation,
            String policyId,
            Integer policyVersion,
            String correctiveAction,
            String sourceEngine,
            boolean verifiedInTranscript,
            boolean resolved
    ) {
    }

    public record ConversationDetail(
            String conversationId,
            String agentId,
            String customerRef,
            Instant timestamp,
            String channel,
            String transcript,
            boolean piiMasked,
            List<Map<String, Object>> events,
            List<String> agentResponses,
            Map<String, Object> metadata,
            String sentiment,
            Integer durationSeconds,
            ProcessingStatus processingStatus,
            AnalysisOutcome analysisOutcome,
            double riskScore,
            Severity highestSeverity,
            int violationCount,
            int criticalViolationCount,
            String aiProviderUsed,
            String aiModelUsed,
            Integer policyVersionApplied,
            Instant createdAt,
            Instant analyzedAt,
            List<FindingSummary> findings
    ) {
    }

    public record AgentMetricDto(
            String agentId,
            long totalCalls,
            double averageRiskScore,
            double safetyScore,
            long totalViolations,
            long criticalViolations
    ) {
    }
}
