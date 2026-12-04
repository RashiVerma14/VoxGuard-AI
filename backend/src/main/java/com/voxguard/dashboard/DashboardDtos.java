package com.voxguard.dashboard;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class DashboardDtos {

    private DashboardDtos() {
    }

    public record OverviewMetrics(
            long totalConversations,
            long callsAnalyzed,
            long pendingCalls,
            double overallSafetyScore,
            double averageRiskScore,
            long criticalViolations,
            long highRiskConversations,
            long openAlerts,
            long criticalOpenAlerts,
            double aiAnalysisSuccessRate,
            long deadLetterCount,
            boolean demoModeActive,
            List<TrendPoint> violationTrends,
            List<DistributionSlice> riskDistribution,
            List<CategoryCount> categoryBreakdown
    ) {
    }

    public record TrendPoint(
            String bucket,
            long totalCalls,
            long violations,
            long criticalCount,
            double averageRiskScore
    ) {
    }

    public record DistributionSlice(
            String name,
            long count
    ) {
    }

    public record CategoryCount(
            String category,
            long count
    ) {
    }

    public record ComponentHealth(
            String name,
            String status,
            String mode,
            String detail,
            long latencyMs
    ) {
    }

    public record SystemHealthResponse(
            Instant checkedAt,
            String overallStatus,
            ComponentHealth database,
            ComponentHealth redis,
            ComponentHealth messaging,
            ComponentHealth aiProvider,
            long queueBacklog,
            long deadLetterCount,
            double throughputPerMinute,
            int activeSseSubscribers,
            long totalAnalyzed,
            double invariantComplianceRate
    ) {
    }

    public record EvaluationCaseResult(
            String label,
            boolean expectedViolation,
            boolean predictedViolation,
            String expectedCategory,
            double riskScore,
            int findingCount,
            String outcome
    ) {
    }

    public record EvaluationMetrics(
            int totalCases,
            int truePositives,
            int falsePositives,
            int trueNegatives,
            int falseNegatives,
            double precision,
            double recall,
            double f1Score,
            double falsePositiveRate,
            List<EvaluationCaseResult> cases
    ) {
    }
}
