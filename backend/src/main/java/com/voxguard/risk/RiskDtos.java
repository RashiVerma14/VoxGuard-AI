package com.voxguard.risk;

import com.voxguard.common.AnalysisOutcome;
import com.voxguard.common.Severity;

import java.util.List;

public final class RiskDtos {

    private RiskDtos() {
    }

    public record RiskFactor(
            String policyId,
            String category,
            Severity severity,
            double baseWeight,
            double confidence,
            double weightedContribution
    ) {
    }

    public record RiskAssessment(
            double riskScore,
            Severity highestSeverity,
            AnalysisOutcome analysisOutcome,
            String riskBand,
            String formulaSummary,
            List<RiskFactor> factors
    ) {
    }
}
