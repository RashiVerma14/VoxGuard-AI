package com.voxguard.anomaly;

import com.voxguard.ai.AiProviderRouter;
import com.voxguard.analysis.SafetyFindingRepository;
import com.voxguard.common.Severity;
import com.voxguard.common.ViolationCategory;
import com.voxguard.config.VoxGuardProperties;
import com.voxguard.conversation.ConversationEntity;
import com.voxguard.conversation.ConversationRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Statistically explainable anomaly detection using rolling window averages,
 * sample standard deviations, z-scores, and explicit configurable thresholds.
 */
@Service
public class AnomalyDetectionService {

    private final ConversationRepository conversationRepository;
    private final SafetyFindingRepository findingRepository;
    private final AiProviderRouter aiProviderRouter;
    private final VoxGuardProperties properties;

    public AnomalyDetectionService(ConversationRepository conversationRepository,
                                   SafetyFindingRepository findingRepository,
                                   AiProviderRouter aiProviderRouter,
                                   VoxGuardProperties properties) {
        this.conversationRepository = conversationRepository;
        this.findingRepository = findingRepository;
        this.aiProviderRouter = aiProviderRouter;
        this.properties = properties;
    }

    public AnomalyDtos.AnomalyReport evaluateAnomalies() {
        List<ConversationEntity> all = conversationRepository.findAll();
        List<AnomalyDtos.AnomalySignal> signals = new ArrayList<>();
        Instant now = Instant.now();
        int minSamples = properties.getAnomaly().getMinBaselineSamples();
        double zThreshold = properties.getAnomaly().getZScoreThreshold();

        if (all.size() >= minSamples) {
            // 1. Agent-level risk score outlier detection (z-score across agents)
            Map<String, List<ConversationEntity>> byAgent = all.stream()
                    .collect(Collectors.groupingBy(ConversationEntity::getAgentId));

            if (byAgent.size() >= 2) {
                Map<String, Double> agentAvgRisk = new LinkedHashMap<>();
                for (var entry : byAgent.entrySet()) {
                    double avg = entry.getValue().stream().mapToDouble(ConversationEntity::getRiskScore).average().orElse(0.0);
                    agentAvgRisk.put(entry.getKey(), avg);
                }
                Stats riskStats = computeStats(agentAvgRisk.values());
                for (var entry : agentAvgRisk.entrySet()) {
                    double z = riskStats.zScore(entry.getValue());
                    if (z >= zThreshold && entry.getValue() >= 35.0) {
                        signals.add(new AnomalyDtos.AnomalySignal(
                                "ANOM-AGENT-" + entry.getKey(),
                                "AGENT_RISK_OUTLIER",
                                z >= 3.0 ? Severity.CRITICAL : Severity.HIGH,
                                entry.getKey(),
                                round2(riskStats.mean),
                                round2(riskStats.stdDev),
                                round2(entry.getValue()),
                                round2(z),
                                String.format("Agent %s mean risk score (%.1f) exceeds fleet baseline (%.1f ± %.1f, z=%.2f)",
                                        entry.getKey(), entry.getValue(), riskStats.mean, riskStats.stdDev, z),
                                now
                        ));
                    }
                }
            }

            // 2. Recent window critical violation rate spike vs historical baseline
            Instant cutoff = now.minus(properties.getAnomaly().getRecentWindowMinutes(), ChronoUnit.MINUTES);
            List<ConversationEntity> recent = all.stream()
                    .filter(c -> c.getCreatedAt().isAfter(cutoff) || c.getConversationTimestamp().isAfter(cutoff))
                    .toList();
            List<ConversationEntity> baseline = all.stream()
                    .filter(c -> !recent.contains(c))
                    .toList();

            if (!recent.isEmpty() && baseline.size() >= 5) {
                double baseCritRate = baseline.stream().mapToDouble(c -> c.getCriticalViolationCount() > 0 ? 1.0 : 0.0).average().orElse(0.0);
                double recentCritRate = recent.stream().mapToDouble(c -> c.getCriticalViolationCount() > 0 ? 1.0 : 0.0).average().orElse(0.0);
                double baseStd = Math.sqrt(Math.max(0.0025, baseCritRate * (1.0 - baseCritRate)));
                double zCrit = (recentCritRate - baseCritRate) / baseStd;
                if (zCrit >= zThreshold && recentCritRate >= 0.25) {
                    signals.add(new AnomalyDtos.AnomalySignal(
                            "ANOM-CRIT-SPIKE",
                            "CRITICAL_VIOLATION_SPIKE",
                            Severity.CRITICAL,
                            "fleet-wide",
                            round2(baseCritRate * 100.0),
                            round2(baseStd * 100.0),
                            round2(recentCritRate * 100.0),
                            round2(zCrit),
                            String.format("Recent critical-call rate (%.1f%%) spiked above baseline (%.1f%%, z=%.2f)",
                                    recentCritRate * 100.0, baseCritRate * 100.0, zCrit),
                            now
                    ));
                }
            }

            // 3. Fleet safety score degradation
            double avgRiskAll = all.stream().mapToDouble(ConversationEntity::getRiskScore).average().orElse(0.0);
            double safetyScore = Math.max(0.0, 100.0 - avgRiskAll);
            if (safetyScore < 72.0) {
                signals.add(new AnomalyDtos.AnomalySignal(
                        "ANOM-SAFETY-DEGRADATION",
                        "SAFETY_SCORE_DEGRADATION",
                        safetyScore < 55.0 ? Severity.CRITICAL : Severity.HIGH,
                        "platform-safety-index",
                        80.0,
                        8.0,
                        round2(safetyScore),
                        round2((80.0 - safetyScore) / 8.0),
                        String.format("Overall fleet safety score degraded to %.1f (threshold >= 72.0)", safetyScore),
                        now
                ));
            }
        }

        // 4. Privacy violation concentration check
        long totalFindings = findingRepository.count();
        if (totalFindings >= 10) {
            long privacyCount = findingRepository.countByCategory().stream()
                    .filter(row -> row[0] == ViolationCategory.PRIVACY_VIOLATION)
                    .mapToLong(row -> ((Number) row[1]).longValue())
                    .sum();
            double privacyShare = (double) privacyCount / totalFindings;
            if (privacyShare > 0.30) {
                signals.add(new AnomalyDtos.AnomalySignal(
                        "ANOM-PRIVACY-SPIKE",
                        "PRIVACY_INCIDENT_CONCENTRATION",
                        Severity.HIGH,
                        "privacy-compliance",
                        15.0,
                        5.0,
                        round2(privacyShare * 100.0),
                        round2((privacyShare * 100.0 - 15.0) / 5.0),
                        String.format("Privacy violations represent %.1f%% of all safety findings (threshold 30%%)", privacyShare * 100.0),
                        now
                ));
            }
        }

        // 5. AI provider abnormal failure rate
        var aiHealth = aiProviderRouter.getHealth();
        if (aiHealth.totalRequests() >= 5 && aiHealth.failureRate() > 0.15) {
            signals.add(new AnomalyDtos.AnomalySignal(
                    "ANOM-AI-FAILURES",
                    "AI_PROVIDER_FAILURE_SPIKE",
                    aiHealth.circuitOpen() ? Severity.CRITICAL : Severity.HIGH,
                    aiHealth.activeProvider(),
                    2.0,
                    3.0,
                    round2(aiHealth.failureRate() * 100.0),
                    round2((aiHealth.failureRate() * 100.0 - 2.0) / 3.0),
                    String.format("AI provider failure rate at %.1f%% (%d/%d failed, circuitOpen=%s)",
                            aiHealth.failureRate() * 100.0, aiHealth.failedRequests(), aiHealth.totalRequests(), aiHealth.circuitOpen()),
                    now
            ));
        }

        return new AnomalyDtos.AnomalyReport(now, all.size(), signals.size(), signals);
    }

    private Stats computeStats(Collection<Double> values) {
        double mean = values.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        double variance = values.stream()
                .mapToDouble(v -> Math.pow(v - mean, 2))
                .average()
                .orElse(0.0);
        double stdDev = Math.max(1.0, Math.sqrt(variance));
        return new Stats(mean, stdDev);
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private record Stats(double mean, double stdDev) {
        double zScore(double val) {
            return (val - mean) / stdDev;
        }
    }
}
