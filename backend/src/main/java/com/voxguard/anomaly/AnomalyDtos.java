package com.voxguard.anomaly;

import com.voxguard.common.Severity;

import java.time.Instant;
import java.util.List;

public final class AnomalyDtos {

    private AnomalyDtos() {
    }

    public record AnomalySignal(
            String id,
            String type,
            Severity severity,
            String subject,
            double baselineMean,
            double baselineStdDev,
            double observedValue,
            double zScore,
            String explanation,
            Instant detectedAt
    ) {
    }

    public record AnomalyReport(
            Instant evaluatedAt,
            int totalConversationsEvaluated,
            int anomaliesDetected,
            List<AnomalySignal> signals
    ) {
    }
}
