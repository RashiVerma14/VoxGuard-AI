package com.voxguard.ingestion;

public interface ConversationAnalysisHandler {
    void processConversation(String conversationId, boolean simulateAiFailure, int attempt);
}
