package com.voxguard.ingestion;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class IngestionDtos {

    private IngestionDtos() {
    }

    public record ConversationIngestRequest(
            @NotBlank(message = "conversationId is required")
            @Size(max = 128)
            String conversationId,

            @NotBlank(message = "agentId is required")
            @Size(max = 128)
            String agentId,

            @NotBlank(message = "customerId is required")
            @Size(max = 128)
            String customerId,

            @NotNull(message = "timestamp is required")
            Instant timestamp,

            @NotBlank(message = "channel is required")
            @Size(max = 48)
            String channel,

            @NotBlank(message = "transcript is required")
            String transcript,

            List<Map<String, Object>> conversationEvents,
            List<String> agentResponses,
            Map<String, Object> metadata,
            String sentiment,

            @Min(0)
            Integer durationSeconds,

            @Size(max = 160)
            String idempotencyKey
    ) {
    }

    public record BatchIngestRequest(
            @NotEmpty(message = "conversations list cannot be empty")
            @Size(max = 250, message = "batch size cannot exceed 250 conversations")
            @Valid
            List<ConversationIngestRequest> conversations
    ) {
    }

    public record ConversationEventRequest(
            @NotBlank(message = "eventId is required")
            @Size(max = 128)
            String eventId,

            @NotBlank(message = "conversationId is required")
            @Size(max = 128)
            String conversationId,

            @NotBlank(message = "agentId is required")
            @Size(max = 128)
            String agentId,

            String customerId,
            String channel,

            @NotBlank(message = "eventType is required")
            String eventType,

            @Min(0)
            int sequenceNumber,

            @NotNull(message = "eventTimestamp is required")
            Instant eventTimestamp,

            String speaker,
            String utterance,
            Map<String, Object> metadata
    ) {
    }

    public record SimulateRequest(
            @Min(1) @Max(100) int count,
            boolean includeAdversarial,
            boolean simulateAiFailure
    ) {
    }

    public record IngestResponse(
            String conversationId,
            String idempotencyKey,
            String status,
            boolean duplicate,
            Instant acceptedAt
    ) {
    }

    public record BatchIngestResponse(
            int totalReceived,
            int acceptedCount,
            int duplicateCount,
            List<IngestResponse> items
    ) {
    }

    public record EventIngestResponse(
            String eventId,
            String conversationId,
            String status,
            boolean duplicate,
            Instant receivedAt
    ) {
    }
}
