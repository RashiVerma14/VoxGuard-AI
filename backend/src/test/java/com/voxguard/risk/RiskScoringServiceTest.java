package com.voxguard.risk;

import com.voxguard.analysis.SafetyFindingEntity;
import com.voxguard.common.AnalysisOutcome;
import com.voxguard.common.Severity;
import com.voxguard.common.ViolationCategory;
import com.voxguard.config.VoxGuardProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RiskScoringServiceTest {

    private RiskScoringService riskScoringService;

    @BeforeEach
    void setUp() {
        riskScoringService = new RiskScoringService(new VoxGuardProperties());
    }

    @Test
    void noViolationsWithSuccessfulAiIsMarkedSafe() {
        var result = riskScoringService.calculate(List.of(), true, true);
        assertThat(result.riskScore()).isEqualTo(0.0);
        assertThat(result.analysisOutcome()).isEqualTo(AnalysisOutcome.SAFE_NO_VIOLATIONS);
        assertThat(result.highestSeverity()).isNull();
    }

    @Test
    void noViolationsWithFailedAiIsMarkedIncompleteNotSafe() {
        var result = riskScoringService.calculate(List.of(), true, false);
        assertThat(result.analysisOutcome()).isEqualTo(AnalysisOutcome.ANALYSIS_INCOMPLETE);
        assertThat(result.analysisOutcome()).isNotEqualTo(AnalysisOutcome.SAFE_NO_VIOLATIONS);
    }

    @Test
    void failedRuleEngineIsMarkedAnalysisFailed() {
        var result = riskScoringService.calculate(List.of(), false, true);
        assertThat(result.analysisOutcome()).isEqualTo(AnalysisOutcome.ANALYSIS_FAILED);
    }

    @Test
    void criticalFindingProducesExpectedWeightedScoreBoundedAt100() {
        SafetyFindingEntity f1 = finding(Severity.CRITICAL, 0.95);
        SafetyFindingEntity f2 = finding(Severity.HIGH, 0.90);
        SafetyFindingEntity f3 = finding(Severity.MEDIUM, 0.85);

        var single = riskScoringService.calculate(List.of(f1), true, true);
        var multi = riskScoringService.calculate(List.of(f1, f2, f3), true, true);

        assertThat(single.riskScore()).isEqualTo(95.0);
        assertThat(multi.riskScore()).isGreaterThan(single.riskScore());
        assertThat(multi.riskScore()).isLessThanOrEqualTo(100.0);
        assertThat(multi.highestSeverity()).isEqualTo(Severity.CRITICAL);
        assertThat(multi.analysisOutcome()).isEqualTo(AnalysisOutcome.VIOLATIONS_DETECTED);
        assertThat(multi.factors()).hasSize(3);
    }

    private SafetyFindingEntity finding(Severity severity, double confidence) {
        SafetyFindingEntity f = new SafetyFindingEntity();
        f.setConversationId("conv-test");
        f.setPolicyId("POL-TEST");
        f.setPolicyVersion(1);
        f.setCategory(ViolationCategory.UNAUTHORIZED_GUARANTEE);
        f.setSeverity(severity);
        f.setConfidence(confidence);
        f.setEvidence("test evidence");
        f.setExplanation("test explanation");
        f.setRecommendedAction("review");
        f.setSourceEngine("RULE_ENGINE");
        f.setDedupKey("key-" + severity + "-" + confidence);
        return f;
    }
}
