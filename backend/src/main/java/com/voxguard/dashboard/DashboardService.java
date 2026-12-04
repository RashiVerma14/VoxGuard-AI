package com.voxguard.dashboard;

import com.voxguard.ai.AiProviderRouter;
import com.voxguard.alert.AlertStatus;
import com.voxguard.alert.SafetyAlertRepository;
import com.voxguard.analysis.SafetyFindingRepository;
import com.voxguard.audit.AuditRecordRepository;
import com.voxguard.common.AnalysisOutcome;
import com.voxguard.common.ProcessingStatus;
import com.voxguard.common.Severity;
import com.voxguard.config.VoxGuardProperties;
import com.voxguard.conversation.ConversationEntity;
import com.voxguard.conversation.ConversationRepository;
import com.voxguard.ingestion.ConversationEventPublisher;
import com.voxguard.invariant.InvariantVerificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class DashboardService {

    private static final DateTimeFormatter HOUR_FMT = DateTimeFormatter.ofPattern("HH:00").withZone(ZoneOffset.UTC);

    private final ConversationRepository conversationRepository;
    private final SafetyFindingRepository findingRepository;
    private final SafetyAlertRepository alertRepository;
    private final AuditRecordRepository auditRepository;
    private final AiProviderRouter aiRouter;
    private final ConversationEventPublisher eventPublisher;
    private final InvariantVerificationService invariantService;
    private final LiveEventBroadcaster broadcaster;
    private final DataSource dataSource;
    private final RedisConnectionFactory redisConnectionFactory;
    private final VoxGuardProperties properties;

    public DashboardService(ConversationRepository conversationRepository,
                            SafetyFindingRepository findingRepository,
                            SafetyAlertRepository alertRepository,
                            AuditRecordRepository auditRepository,
                            AiProviderRouter aiRouter,
                            ConversationEventPublisher eventPublisher,
                            InvariantVerificationService invariantService,
                            LiveEventBroadcaster broadcaster,
                            DataSource dataSource,
                            @Autowired(required = false) RedisConnectionFactory redisConnectionFactory,
                            VoxGuardProperties properties) {
        this.conversationRepository = conversationRepository;
        this.findingRepository = findingRepository;
        this.alertRepository = alertRepository;
        this.auditRepository = auditRepository;
        this.aiRouter = aiRouter;
        this.eventPublisher = eventPublisher;
        this.invariantService = invariantService;
        this.broadcaster = broadcaster;
        this.dataSource = dataSource;
        this.redisConnectionFactory = redisConnectionFactory;
        this.properties = properties;
    }

    public DashboardDtos.OverviewMetrics getOverview() {
        long total = conversationRepository.count();
        long analyzed = conversationRepository.countByProcessingStatus(ProcessingStatus.COMPLETED);
        long pending = conversationRepository.countByProcessingStatus(ProcessingStatus.QUEUED)
                + conversationRepository.countByProcessingStatus(ProcessingStatus.PROCESSING);
        double avgRisk = Math.round(conversationRepository.averageRiskScore() * 100.0) / 100.0;
        double safetyScore = Math.max(0.0, Math.round((100.0 - avgRisk) * 100.0) / 100.0);

        long criticalCalls = conversationRepository.countByHighestSeverity(Severity.CRITICAL);
        long highRiskCalls = conversationRepository.countByRiskScoreGreaterThanEqual(65.0);

        List<AlertStatus> activeAlertStatuses = List.of(AlertStatus.OPEN, AlertStatus.ACKNOWLEDGED, AlertStatus.ESCALATED);
        long openAlerts = alertRepository.countByStatusIn(activeAlertStatuses);
        long criticalOpenAlerts = alertRepository.countBySeverityAndStatusIn(Severity.CRITICAL, activeAlertStatuses);

        long aiSuccess = auditRepository.countByAiAnalysisSucceededTrue();
        long aiFail = auditRepository.countByAiAnalysisSucceededFalse();
        long aiTotal = aiSuccess + aiFail;
        double aiSuccessRate = aiTotal == 0 ? 100.0 : Math.round((aiSuccess * 10000.0) / aiTotal) / 100.0;

        // Trends grouped by hour across last 24h
        List<ConversationEntity> recentCalls = conversationRepository
                .findByConversationTimestampAfterOrderByConversationTimestampAsc(Instant.now().minus(24, ChronoUnit.HOURS));
        Map<String, List<ConversationEntity>> byBucket = new LinkedHashMap<>();
        for (ConversationEntity c : recentCalls) {
            String key = HOUR_FMT.format(c.getConversationTimestamp());
            byBucket.computeIfAbsent(key, k -> new ArrayList<>()).add(c);
        }
        List<DashboardDtos.TrendPoint> trends = byBucket.entrySet().stream()
                .map(e -> {
                    long calls = e.getValue().size();
                    long viols = e.getValue().stream().filter(c -> c.getViolationCount() > 0).count();
                    long crits = e.getValue().stream().mapToLong(ConversationEntity::getCriticalViolationCount).sum();
                    double bucketRisk = Math.round(e.getValue().stream()
                            .mapToDouble(ConversationEntity::getRiskScore).average().orElse(0.0) * 100.0) / 100.0;
                    return new DashboardDtos.TrendPoint(e.getKey(), calls, viols, crits, bucketRisk);
                })
                .toList();

        List<DashboardDtos.DistributionSlice> riskDist = List.of(
                new DashboardDtos.DistributionSlice("Safe", conversationRepository.countByAnalysisOutcome(AnalysisOutcome.SAFE_NO_VIOLATIONS)),
                new DashboardDtos.DistributionSlice("Low/Medium", conversationRepository.countByHighestSeverity(Severity.LOW)
                        + conversationRepository.countByHighestSeverity(Severity.MEDIUM)),
                new DashboardDtos.DistributionSlice("High", conversationRepository.countByHighestSeverity(Severity.HIGH)),
                new DashboardDtos.DistributionSlice("Critical", criticalCalls),
                new DashboardDtos.DistributionSlice("Incomplete/Failed",
                        conversationRepository.countByAnalysisOutcome(AnalysisOutcome.ANALYSIS_INCOMPLETE)
                                + conversationRepository.countByAnalysisOutcome(AnalysisOutcome.ANALYSIS_FAILED))
        );

        List<DashboardDtos.CategoryCount> categories = findingRepository.countByCategory().stream()
                .map(r -> new DashboardDtos.CategoryCount(r[0].toString(), ((Number) r[1]).longValue()))
                .toList();

        return new DashboardDtos.OverviewMetrics(
                total, analyzed, pending, safetyScore, avgRisk,
                criticalCalls, highRiskCalls, openAlerts, criticalOpenAlerts,
                aiSuccessRate, eventPublisher.getDeadLetterCount(),
                properties.getDemo().isSeedEnabled(),
                trends, riskDist, categories
        );
    }

    public DashboardDtos.SystemHealthResponse getSystemHealth() {
        DashboardDtos.ComponentHealth dbHealth = probeDatabase();
        DashboardDtos.ComponentHealth redisHealth = probeRedis();
        var ai = aiRouter.getHealth();
        DashboardDtos.ComponentHealth aiHealth = new DashboardDtos.ComponentHealth(
                "AI Safety Provider",
                ai.healthy() ? "UP" : "DEGRADED",
                ai.activeProvider(),
                "Model=" + ai.model() + ", failureRate=" + (ai.failureRate() * 100.0) + "%, circuitOpen=" + ai.circuitOpen(),
                0L
        );
        DashboardDtos.ComponentHealth msgHealth = new DashboardDtos.ComponentHealth(
                "Event Pipeline",
                "UP",
                eventPublisher.getMessagingMode(),
                "QueueBacklog=" + eventPublisher.getPendingQueueSize() + ", DLT=" + eventPublisher.getDeadLetterCount(),
                0L
        );

        long recentWindowCalls = conversationRepository
                .findByConversationTimestampAfterOrderByConversationTimestampAsc(Instant.now().minus(10, ChronoUnit.MINUTES))
                .size();
        double throughputPerMin = Math.round((recentWindowCalls / 10.0) * 100.0) / 100.0;
        var invSummary = invariantService.getSystemSummary();

        String overall = "UP".equals(dbHealth.status()) && !"DOWN".equals(aiHealth.status()) ? "HEALTHY" : "DEGRADED";

        return new DashboardDtos.SystemHealthResponse(
                Instant.now(),
                overall,
                dbHealth,
                redisHealth,
                msgHealth,
                aiHealth,
                eventPublisher.getPendingQueueSize(),
                eventPublisher.getDeadLetterCount(),
                throughputPerMin,
                broadcaster.getActiveSubscribers(),
                conversationRepository.countByProcessingStatus(ProcessingStatus.COMPLETED),
                invSummary.complianceRate()
        );
    }

    private DashboardDtos.ComponentHealth probeDatabase() {
        long start = System.currentTimeMillis();
        try (Connection conn = dataSource.getConnection(); Statement st = conn.createStatement()) {
            st.execute("SELECT 1");
            String product = conn.getMetaData().getDatabaseProductName();
            return new DashboardDtos.ComponentHealth("Database", "UP", product, "Connection pool healthy",
                    System.currentTimeMillis() - start);
        } catch (Exception ex) {
            return new DashboardDtos.ComponentHealth("Database", "DOWN", "JDBC", ex.getMessage(),
                    System.currentTimeMillis() - start);
        }
    }

    private DashboardDtos.ComponentHealth probeRedis() {
        if (redisConnectionFactory == null) {
            return new DashboardDtos.ComponentHealth("Redis Cache / Rate Limiter", "UP", "in-memory-fallback",
                    "Local profile active; using in-memory sliding window rate limiter", 0L);
        }
        long start = System.currentTimeMillis();
        try (var conn = redisConnectionFactory.getConnection()) {
            String pong = conn.ping();
            return new DashboardDtos.ComponentHealth("Redis Cache / Rate Limiter", "UP", "redis",
                    "PING=" + pong, System.currentTimeMillis() - start);
        } catch (Exception ex) {
            return new DashboardDtos.ComponentHealth("Redis Cache / Rate Limiter", "DEGRADED", "redis-fallback",
                    ex.getMessage(), System.currentTimeMillis() - start);
        }
    }
}
