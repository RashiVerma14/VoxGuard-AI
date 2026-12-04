package com.voxguard.risk;

import com.voxguard.analysis.SafetyFindingEntity;
import com.voxguard.common.AnalysisOutcome;
import com.voxguard.common.Severity;
import com.voxguard.config.VoxGuardProperties;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Transparent, configurable confidence-weighted risk scoring engine.
 * Score is strictly bounded to [0.0, 100.0] and explicitly distinguishes
 * SAFE_NO_VIOLATIONS vs ANALYSIS_INCOMPLETE vs ANALYSIS_FAILED vs VIOLATIONS_DETECTED.
 */
@Service
public class RiskScoringService {

    private final VoxGuardProperties properties;

    public RiskScoringService(VoxGuardProperties properties) {
        this.properties = properties;
    }

    public RiskDtos.RiskAssessment calculate(List<SafetyFindingEntity> findings,
                                             boolean ruleEngineSucceeded,
                                             boolean aiSucceeded) {
        if (!ruleEngineSucceeded) {
            return new RiskDtos.RiskAssessment(
                    0.0,
                    null,
                    AnalysisOutcome.ANALYSIS_FAILED,
                    "UNKNOWN_FAILED",
                    "Rule engine execution failed; conversation cannot be marked safe.",
                    List.of()
            );
        }

        if (findings == null || findings.isEmpty()) {
            AnalysisOutcome outcome = aiSucceeded
                    ? AnalysisOutcome.SAFE_NO_VIOLATIONS
                    : AnalysisOutcome.ANALYSIS_INCOMPLETE;
            String band = aiSucceeded ? "LOW" : "INCOMPLETE";
            String summary = aiSucceeded
                    ? "0 violations detected across deterministic rules and AI semantic check."
                    : "0 deterministic violations, but AI semantic analysis failed/incomplete (not marked SAFE).";
            return new RiskDtos.RiskAssessment(0.0, null, outcome, band, summary, List.of());
        }

        List<RiskDtos.RiskFactor> factors = new ArrayList<>();
        Severity highest = null;

        for (SafetyFindingEntity f : findings) {
            highest = Severity.max(highest, f.getSeverity());
            double weight = weightFor(f.getSeverity());
            double conf = clamp(f.getConfidence(), 0.0, 1.0);
            double contribution = Math.min(100.0, weight * conf);
            factors.add(new RiskDtos.RiskFactor(
                    f.getPolicyId(),
                    f.getCategory().name(),
                    f.getSeverity(),
                    weight,
                    round2(conf),
                    round2(contribution)
            ));
        }

        List<RiskDtos.RiskFactor> sorted = factors.stream()
                .sorted(Comparator.comparingDouble(RiskDtos.RiskFactor::weightedContribution).reversed())
                .toList();

        double floor = sorted.get(0).weightedContribution();
        double alpha = clamp(properties.getRisk().getAggregationAlpha(), 0.1, 1.0);

        double survivalProduct = 1.0;
        for (int i = 1; i < sorted.size(); i++) {
            double cNorm = clamp(sorted.get(i).weightedContribution() / 100.0, 0.0, 1.0);
            survivalProduct *= (1.0 - alpha * cNorm);
        }
        double bonus = (100.0 - floor) * (1.0 - survivalProduct);
        double finalScore = round2(clamp(floor + bonus, 0.0, 100.0));

        AnalysisOutcome outcome = aiSucceeded
                ? AnalysisOutcome.VIOLATIONS_DETECTED
                : AnalysisOutcome.ANALYSIS_INCOMPLETE;

        return new RiskDtos.RiskAssessment(
                finalScore,
                highest,
                outcome,
                bandFor(finalScore),
                String.format("floor(%.2f) + diminishingBonus(%.2f, alpha=%.2f) = %.2f", floor, bonus, alpha, finalScore),
                sorted
        );
    }

    public double weightFor(Severity severity) {
        var w = properties.getRisk().getWeights();
        return switch (severity) {
            case CRITICAL -> w.getCritical();
            case HIGH -> w.getHigh();
            case MEDIUM -> w.getMedium();
            case LOW -> w.getLow();
        };
    }

    private String bandFor(double score) {
        if (score >= 80.0) return "CRITICAL";
        if (score >= 55.0) return "HIGH";
        if (score >= 25.0) return "MEDIUM";
        return "LOW";
    }

    private double clamp(double val, double min, double max) {
        return Math.max(min, Math.min(max, val));
    }

    private double round2(double val) {
        return Math.round(val * 100.0) / 100.0;
    }
}
