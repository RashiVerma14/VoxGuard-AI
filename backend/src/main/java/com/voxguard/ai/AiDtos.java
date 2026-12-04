package com.voxguard.ai;

import com.voxguard.common.Severity;
import com.voxguard.common.ViolationCategory;

import java.util.List;

public final class AiDtos {

    private AiDtos() {
    }

    public record AiAnalysisRequest(
            String conversationId,
            String agentId,
            String transcript,
            List<String> activePolicyCodes,
            boolean simulateFailure
    ) {
    }

    public record AiFindingCandidate(
            ViolationCategory category,
            Severity severity,
            double confidence,
            String evidence,
            String explanation,
            String policyId,
            String recommendedAction,
            boolean verifiedInTranscript,
            boolean lowConfidence
    ) {
    }

    public record AiAnalysisResult(
            boolean success,
            String providerName,
            String modelName,
            String statusCode,
            String errorMessage,
            List<AiFindingCandidate> findings,
            long latencyMs
    ) {
    }

    public record AiProviderHealth(
            String activeProvider,
            String model,
            boolean healthy,
            boolean circuitOpen,
            long totalRequests,
            long failedRequests,
            double failureRate,
            String lastError
    ) {
    }
}
