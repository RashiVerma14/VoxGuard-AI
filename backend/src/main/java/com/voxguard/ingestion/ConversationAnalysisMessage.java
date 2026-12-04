package com.voxguard.ingestion;

public record ConversationAnalysisMessage(
        String conversationId,
        String idempotencyKey,
        int attempt,
        boolean simulateAiFailure
) {
}
