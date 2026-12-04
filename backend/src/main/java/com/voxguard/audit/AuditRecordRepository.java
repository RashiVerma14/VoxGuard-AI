package com.voxguard.audit;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

public interface AuditRecordRepository extends JpaRepository<AuditRecordEntity, UUID>,
        JpaSpecificationExecutor<AuditRecordEntity> {

    List<AuditRecordEntity> findByConversationIdOrderByAnalyzedAtDesc(String conversationId);

    boolean existsByConversationId(String conversationId);

    long countByAiAnalysisSucceededTrue();

    long countByAiAnalysisSucceededFalse();

    long countByInvariantsPassedTrue();
}
