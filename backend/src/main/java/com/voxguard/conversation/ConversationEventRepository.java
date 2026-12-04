package com.voxguard.conversation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConversationEventRepository extends JpaRepository<ConversationEventEntity, UUID> {
    Optional<ConversationEventEntity> findByEventId(String eventId);
    boolean existsByEventId(String eventId);
    List<ConversationEventEntity> findByConversationIdOrderBySequenceNumberAscEventTimestampAsc(String conversationId);
}
