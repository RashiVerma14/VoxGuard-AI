package com.voxguard.ai;

import com.voxguard.config.VoxGuardProperties;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Selects the configured AI safety provider, maintains circuit-breaker state,
 * and records real-time AI health telemetry.
 */
@Service
public class AiProviderRouter {

    private static final int CIRCUIT_FAILURE_THRESHOLD = 5;
    private static final long CIRCUIT_OPEN_SECONDS = 30L;

    private final VoxGuardProperties properties;
    private final MockAiProvider mockAiProvider;
    private final OpenAiCompatibleAiProvider openAiCompatibleAiProvider;

    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong failedRequests = new AtomicLong(0);
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private volatile Instant circuitOpenedAt = null;
    private volatile String lastError = null;

    public AiProviderRouter(VoxGuardProperties properties,
                            MockAiProvider mockAiProvider,
                            OpenAiCompatibleAiProvider openAiCompatibleAiProvider) {
        this.properties = properties;
        this.mockAiProvider = mockAiProvider;
        this.openAiCompatibleAiProvider = openAiCompatibleAiProvider;
    }

    public AiDtos.AiAnalysisResult analyze(AiDtos.AiAnalysisRequest request) {
        totalRequests.incrementAndGet();
        AiSafetyProvider selected = selectProvider();

        if (isCircuitOpen() && !request.simulateFailure()) {
            failedRequests.incrementAndGet();
            lastError = "Circuit breaker open due to consecutive AI failures";
            return new AiDtos.AiAnalysisResult(
                    false,
                    selected.getProviderName(),
                    properties.getAi().getModel(),
                    "CIRCUIT_OPEN",
                    lastError,
                    List.of(),
                    0L
            );
        }

        AiDtos.AiAnalysisResult result = selected.analyze(request);
        if (result.success()) {
            consecutiveFailures.set(0);
            circuitOpenedAt = null;
        } else {
            failedRequests.incrementAndGet();
            lastError = result.statusCode() + ": " + result.errorMessage();
            if (!request.simulateFailure() && consecutiveFailures.incrementAndGet() >= CIRCUIT_FAILURE_THRESHOLD) {
                circuitOpenedAt = Instant.now();
            }
        }
        return result;
    }

    public AiDtos.AiProviderHealth getHealth() {
        long total = totalRequests.get();
        long failed = failedRequests.get();
        double rate = total == 0 ? 0.0 : (double) failed / total;
        boolean open = isCircuitOpen();
        AiSafetyProvider selected = selectProvider();
        return new AiDtos.AiProviderHealth(
                selected.getProviderName(),
                "mock".equalsIgnoreCase(properties.getAi().getProvider())
                        ? "voxguard-mock-llm-v1"
                        : properties.getAi().getModel(),
                !open && rate < 0.5,
                open,
                total,
                failed,
                Math.round(rate * 10000.0) / 10000.0,
                lastError
        );
    }

    public void resetHealthMetrics() {
        totalRequests.set(0);
        failedRequests.set(0);
        consecutiveFailures.set(0);
        circuitOpenedAt = null;
        lastError = null;
    }

    private AiSafetyProvider selectProvider() {
        String configured = properties.getAi().getProvider();
        if ("openai-compatible".equalsIgnoreCase(configured) || "groq".equalsIgnoreCase(configured)) {
            return openAiCompatibleAiProvider;
        }
        return mockAiProvider;
    }

    private boolean isCircuitOpen() {
        Instant opened = circuitOpenedAt;
        if (opened == null) return false;
        if (Instant.now().isAfter(opened.plusSeconds(CIRCUIT_OPEN_SECONDS))) {
            circuitOpenedAt = null;
            consecutiveFailures.set(0);
            return false;
        }
        return true;
    }
}
