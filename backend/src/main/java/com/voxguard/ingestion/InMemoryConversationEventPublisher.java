package com.voxguard.ingestion;

import com.voxguard.common.PiiMasker;
import com.voxguard.common.ProcessingStatus;
import com.voxguard.conversation.ConversationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

@Component
@ConditionalOnProperty(name = "voxguard.ingestion.messaging-mode", havingValue = "in-memory", matchIfMissing = true)
public class InMemoryConversationEventPublisher implements ConversationEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(InMemoryConversationEventPublisher.class);
    private static final int MAX_ATTEMPTS = 3;

    private final ThreadPoolTaskExecutor executor;
    private final ConversationAnalysisHandler handler;
    private final DeadLetterEventRepository dltRepository;
    private final ConversationRepository conversationRepository;
    private final AtomicLong pendingCounter = new AtomicLong(0);

    public InMemoryConversationEventPublisher(
            @Qualifier("analysisExecutor") ThreadPoolTaskExecutor executor,
            @Lazy ConversationAnalysisHandler handler,
            DeadLetterEventRepository dltRepository,
            ConversationRepository conversationRepository) {
        this.executor = executor;
        this.handler = handler;
        this.dltRepository = dltRepository;
        this.conversationRepository = conversationRepository;
    }

    @Override
    public void publish(ConversationAnalysisMessage message) {
        pendingCounter.incrementAndGet();
        executor.execute(() -> processWithRetry(message));
    }

    private void processWithRetry(ConversationAnalysisMessage message) {
        try {
            int attempt = message.attempt();
            while (attempt <= MAX_ATTEMPTS) {
                try {
                    handler.processConversation(message.conversationId(), message.simulateAiFailure(), attempt);
                    return;
                } catch (Exception ex) {
                    log.warn("Processing failed for conversation {} on attempt {}/{}: {}",
                            message.conversationId(), attempt, MAX_ATTEMPTS, PiiMasker.maskSensitiveData(ex.getMessage()));
                    if (attempt == MAX_ATTEMPTS) {
                        recordDeadLetter(message, attempt, ex.getMessage());
                        return;
                    }
                    attempt++;
                    try {
                        Thread.sleep(50L * attempt);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        recordDeadLetter(message, attempt, "Interrupted during retry backoff");
                        return;
                    }
                }
            }
        } finally {
            pendingCounter.updateAndGet(v -> Math.max(0L, v - 1L));
        }
    }

    private void recordDeadLetter(ConversationAnalysisMessage message, int attempts, String errorMessage) {
        DeadLetterEventEntity dlt = new DeadLetterEventEntity();
        dlt.setConversationId(message.conversationId());
        dlt.setIdempotencyKey(message.idempotencyKey());
        dlt.setAttempts(attempts);
        dlt.setErrorMessage(PiiMasker.maskSensitiveData(errorMessage != null ? errorMessage : "Unknown failure"));
        dltRepository.save(dlt);

        conversationRepository.findByConversationId(message.conversationId()).ifPresent(c -> {
            c.setProcessingStatus(ProcessingStatus.DEAD_LETTERED);
            conversationRepository.save(c);
        });
    }

    @Override
    public long getPendingQueueSize() {
        return Math.max(pendingCounter.get(), executor.getThreadPoolExecutor().getQueue().size());
    }

    @Override
    public long getDeadLetterCount() {
        return dltRepository.count();
    }

    @Override
    public String getMessagingMode() {
        return "in-memory-async";
    }
}
