package com.voxguard.ingestion;

public interface ConversationEventPublisher {
    void publish(ConversationAnalysisMessage message);
    long getPendingQueueSize();
    long getDeadLetterCount();
    String getMessagingMode();
}
