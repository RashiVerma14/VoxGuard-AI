package com.voxguard.ingestion;

import com.voxguard.common.AnalysisOutcome;
import com.voxguard.common.JsonUtils;
import com.voxguard.common.ProcessingStatus;
import com.voxguard.config.VoxGuardProperties;
import com.voxguard.conversation.ConversationEntity;
import com.voxguard.conversation.ConversationEventEntity;
import com.voxguard.conversation.ConversationEventRepository;
import com.voxguard.conversation.ConversationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class IngestionService {

    private final ConversationRepository conversationRepository;
    private final ConversationEventRepository eventRepository;
    private final ConversationEventPublisher eventPublisher;
    private final VoxGuardProperties properties;
    private final TransactionTemplate requiresNewTx;

    public IngestionService(ConversationRepository conversationRepository,
                            ConversationEventRepository eventRepository,
                            ConversationEventPublisher eventPublisher,
                            VoxGuardProperties properties,
                            PlatformTransactionManager transactionManager) {
        this.conversationRepository = conversationRepository;
        this.eventRepository = eventRepository;
        this.eventPublisher = eventPublisher;
        this.properties = properties;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public IngestionDtos.IngestResponse ingestConversation(IngestionDtos.ConversationIngestRequest request,
                                                           String headerIdempotencyKey,
                                                           boolean simulateAiFailure) {
        validateTranscriptLength(request.transcript());

        String effectiveKey = resolveIdempotencyKey(request.conversationId(), request.idempotencyKey(), headerIdempotencyKey);

        var existingByKey = conversationRepository.findByIdempotencyKey(effectiveKey);
        if (existingByKey.isPresent()) {
            return new IngestionDtos.IngestResponse(
                    existingByKey.get().getConversationId(),
                    effectiveKey,
                    existingByKey.get().getProcessingStatus().name(),
                    true,
                    existingByKey.get().getCreatedAt()
            );
        }

        var existingByConv = conversationRepository.findByConversationId(request.conversationId());
        if (existingByConv.isPresent()) {
            return new IngestionDtos.IngestResponse(
                    existingByConv.get().getConversationId(),
                    existingByConv.get().getIdempotencyKey(),
                    existingByConv.get().getProcessingStatus().name(),
                    true,
                    existingByConv.get().getCreatedAt()
            );
        }

        ConversationEntity entity = new ConversationEntity();
        entity.setConversationId(request.conversationId().trim());
        entity.setIdempotencyKey(effectiveKey);
        entity.setAgentId(request.agentId().trim());
        entity.setCustomerId(request.customerId().trim());
        entity.setConversationTimestamp(request.timestamp());
        entity.setChannel(request.channel().trim());
        entity.setTranscript(request.transcript());
        entity.setConversationEventsJson(JsonUtils.toJson(request.conversationEvents() != null ? request.conversationEvents() : List.of()));
        entity.setAgentResponsesJson(JsonUtils.toJson(request.agentResponses() != null ? request.agentResponses() : List.of()));
        entity.setMetadataJson(JsonUtils.toJson(request.metadata() != null ? request.metadata() : java.util.Map.of()));
        entity.setSentiment(request.sentiment());
        entity.setDurationSeconds(request.durationSeconds());
        entity.setProcessingStatus(ProcessingStatus.QUEUED);
        entity.setAnalysisOutcome(AnalysisOutcome.PENDING);

        try {
            requiresNewTx.executeWithoutResult(status -> conversationRepository.saveAndFlush(entity));
        } catch (DataIntegrityViolationException ex) {
            // Concurrent duplicate submission race-safe idempotency
            return new IngestionDtos.IngestResponse(
                    request.conversationId(),
                    effectiveKey,
                    ProcessingStatus.QUEUED.name(),
                    true,
                    Instant.now()
            );
        }

        eventPublisher.publish(new ConversationAnalysisMessage(
                entity.getConversationId(),
                entity.getIdempotencyKey(),
                1,
                simulateAiFailure
        ));

        return new IngestionDtos.IngestResponse(
                entity.getConversationId(),
                entity.getIdempotencyKey(),
                entity.getProcessingStatus().name(),
                false,
                entity.getCreatedAt()
        );
    }

    public IngestionDtos.BatchIngestResponse ingestBatch(IngestionDtos.BatchIngestRequest request, boolean simulateAiFailure) {
        if (request.conversations().size() > properties.getIngestion().getMaxBatchSize()) {
            throw new IllegalArgumentException("Batch exceeds maximum allowed size of "
                    + properties.getIngestion().getMaxBatchSize());
        }
        List<IngestionDtos.IngestResponse> items = new ArrayList<>(request.conversations().size());
        int accepted = 0;
        int duplicates = 0;

        for (var item : request.conversations()) {
            IngestionDtos.IngestResponse res = ingestConversation(item, null, simulateAiFailure);
            items.add(res);
            if (res.duplicate()) {
                duplicates++;
            } else {
                accepted++;
            }
        }
        return new IngestionDtos.BatchIngestResponse(request.conversations().size(), accepted, duplicates, items);
    }

    public IngestionDtos.EventIngestResponse ingestEvent(IngestionDtos.ConversationEventRequest request) {
        if (eventRepository.existsByEventId(request.eventId())) {
            return new IngestionDtos.EventIngestResponse(
                    request.eventId(),
                    request.conversationId(),
                    "DUPLICATE_IGNORED",
                    true,
                    Instant.now()
            );
        }

        ConversationEventEntity event = new ConversationEventEntity();
        event.setEventId(request.eventId().trim());
        event.setConversationId(request.conversationId().trim());
        event.setEventType(request.eventType().trim());
        event.setSequenceNumber(request.sequenceNumber());
        event.setEventTimestamp(request.eventTimestamp());
        event.setPayloadJson(JsonUtils.toJson(request));
        event.setProcessed(false);

        try {
            requiresNewTx.executeWithoutResult(status -> eventRepository.saveAndFlush(event));
        } catch (DataIntegrityViolationException ex) {
            return new IngestionDtos.EventIngestResponse(
                    request.eventId(),
                    request.conversationId(),
                    "DUPLICATE_IGNORED",
                    true,
                    Instant.now()
            );
        }

        // Rebuild ordered transcript across out-of-order events
        List<ConversationEventEntity> orderedEvents = eventRepository
                .findByConversationIdOrderBySequenceNumberAscEventTimestampAsc(request.conversationId());

        String rebuiltTranscript = orderedEvents.stream()
                .map(ev -> {
                    try {
                        var parsed = JsonUtils.fromJson(ev.getPayloadJson(), IngestionDtos.ConversationEventRequest.class);
                        if (parsed.utterance() == null || parsed.utterance().isBlank()) {
                            return null;
                        }
                        String speaker = parsed.speaker() != null ? parsed.speaker().toUpperCase() : "UNKNOWN";
                        return speaker + ": " + parsed.utterance();
                    } catch (Exception e) {
                        return null;
                    }
                })
                .filter(line -> line != null && !line.isBlank())
                .collect(Collectors.joining("\n"));

        if (rebuiltTranscript.isBlank()) {
            rebuiltTranscript = "[EVENT:" + request.eventType() + "]";
        }
        validateTranscriptLength(rebuiltTranscript);

        ConversationEntity conversation = conversationRepository.findByConversationId(request.conversationId())
                .orElseGet(() -> {
                    ConversationEntity created = new ConversationEntity();
                    created.setConversationId(request.conversationId());
                    created.setIdempotencyKey("conv-" + request.conversationId());
                    created.setAgentId(request.agentId());
                    created.setCustomerId(request.customerId() != null ? request.customerId() : "anon-event-customer");
                    created.setConversationTimestamp(request.eventTimestamp());
                    created.setChannel(request.channel() != null ? request.channel() : "VOICE_STREAM");
                    return created;
                });

        conversation.setTranscript(rebuiltTranscript);
        conversation.setUpdatedAt(Instant.now());
        conversation.setProcessingStatus(ProcessingStatus.QUEUED);
        conversationRepository.save(conversation);

        event.setProcessed(true);
        eventRepository.save(event);

        if ("CALL_ENDED".equalsIgnoreCase(request.eventType()) || "TRANSCRIPT_FINALIZED".equalsIgnoreCase(request.eventType())) {
            eventPublisher.publish(new ConversationAnalysisMessage(
                    conversation.getConversationId(),
                    conversation.getIdempotencyKey(),
                    1,
                    false
            ));
        }

        return new IngestionDtos.EventIngestResponse(
                event.getEventId(),
                conversation.getConversationId(),
                "ACCEPTED",
                false,
                event.getReceivedAt()
        );
    }

    private void validateTranscriptLength(String transcript) {
        if (transcript != null && transcript.length() > properties.getIngestion().getMaxTranscriptLength()) {
            throw new IllegalArgumentException("Transcript length exceeds maximum limit of "
                    + properties.getIngestion().getMaxTranscriptLength() + " characters");
        }
    }

    private String resolveIdempotencyKey(String conversationId, String bodyKey, String headerKey) {
        if (headerKey != null && !headerKey.isBlank()) {
            return headerKey.trim();
        }
        if (bodyKey != null && !bodyKey.isBlank()) {
            return bodyKey.trim();
        }
        return "conv:" + conversationId.trim();
    }
}
