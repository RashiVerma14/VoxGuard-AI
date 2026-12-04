package com.voxguard.ingestion;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.voxguard.common.PiiMasker;
import com.voxguard.common.ProcessingStatus;
import com.voxguard.config.VoxGuardProperties;
import com.voxguard.conversation.ConversationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Lazy;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "voxguard.ingestion.messaging-mode", havingValue = "kafka")
public class KafkaConversationEventPublisher implements ConversationEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaConversationEventPublisher.class);
    private static final int MAX_ATTEMPTS = 3;

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final VoxGuardProperties properties;
    private final ConversationAnalysisHandler handler;
    private final DeadLetterEventRepository dltRepository;
    private final ConversationRepository conversationRepository;

    public KafkaConversationEventPublisher(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            VoxGuardProperties properties,
            @Lazy ConversationAnalysisHandler handler,
            DeadLetterEventRepository dltRepository,
            ConversationRepository conversationRepository) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.handler = handler;
        this.dltRepository = dltRepository;
        this.conversationRepository = conversationRepository;
    }

    @Override
    public void publish(ConversationAnalysisMessage message) {
        try {
            String payload = objectMapper.writeValueAsString(message);
            kafkaTemplate.send(properties.getIngestion().getKafkaTopic(), message.conversationId(), payload);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to publish conversation event to Kafka", ex);
        }
    }

    @KafkaListener(topics = "${voxguard.ingestion.kafka-topic:voxguard.conversations.ingest}",
            groupId = "voxguard-safety-workers")
    public void consume(String payload) {
        ConversationAnalysisMessage message;
        try {
            message = objectMapper.readValue(payload, ConversationAnalysisMessage.class);
        } catch (Exception ex) {
            log.error("Discarding unparseable Kafka message to DLT: {}", PiiMasker.maskSensitiveData(ex.getMessage()));
            kafkaTemplate.send(properties.getIngestion().getKafkaDltTopic(), payload);
            return;
        }

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                handler.processConversation(message.conversationId(), message.simulateAiFailure(), attempt);
                return;
            } catch (Exception ex) {
                log.warn("Kafka worker failed for {} attempt {}/{}: {}",
                        message.conversationId(), attempt, MAX_ATTEMPTS, PiiMasker.maskSensitiveData(ex.getMessage()));
                if (attempt == MAX_ATTEMPTS) {
                    DeadLetterEventEntity dlt = new DeadLetterEventEntity();
                    dlt.setConversationId(message.conversationId());
                    dlt.setIdempotencyKey(message.idempotencyKey());
                    dlt.setAttempts(attempt);
                    dlt.setErrorMessage(PiiMasker.maskSensitiveData(ex.getMessage() != null ? ex.getMessage() : "Kafka processing failure"));
                    dltRepository.save(dlt);
                    conversationRepository.findByConversationId(message.conversationId()).ifPresent(c -> {
                        c.setProcessingStatus(ProcessingStatus.DEAD_LETTERED);
                        conversationRepository.save(c);
                    });
                    kafkaTemplate.send(properties.getIngestion().getKafkaDltTopic(), message.conversationId(), payload);
                }
            }
        }
    }

    @Override
    public long getPendingQueueSize() {
        return conversationRepository.countByProcessingStatus(ProcessingStatus.QUEUED)
                + conversationRepository.countByProcessingStatus(ProcessingStatus.PROCESSING);
    }

    @Override
    public long getDeadLetterCount() {
        return dltRepository.count();
    }

    @Override
    public String getMessagingMode() {
        return "kafka";
    }
}
