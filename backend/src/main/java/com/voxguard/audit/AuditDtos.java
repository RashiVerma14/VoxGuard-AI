package com.voxguard.audit;

import com.voxguard.common.AnalysisOutcome;
import com.voxguard.common.ProcessingStatus;

import java.time.Instant;
import java.util.UUID;

public final class AuditDtos {

    private AuditDtos() {
    }

    public record AuditRecordResponse(
            UUID id,
            String conversationId,
            String agentId,
            Instant analyzedAt,
            int policyBundleVersion,
            String aiProvider,
            String aiModel,
            boolean ruleEngineExecuted,
            boolean aiAnalysisSucceeded,
            String ruleEngineResultsJson,
            String llmFindingsJson,
            double finalRiskScore,
            ProcessingStatus processingStatus,
            AnalysisOutcome analysisOutcome,
            long processingDurationMs,
            int attemptNumber,
            String errorDetails,
            boolean invariantsPassed,
            String invariantReportJson
    ) {
    }
}
