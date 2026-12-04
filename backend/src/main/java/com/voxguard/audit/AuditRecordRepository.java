package com.voxguard.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface AuditRecordRepository extends JpaRepository<AuditRecordEntity, UUID> {

    List<AuditRecordEntity> findByConversationIdOrderByAnalyzedAtDesc(String conversationId);

    boolean existsByConversationId(String conversationId);

    long countByAiAnalysisSucceededTrue();

    long countByAiAnalysisSucceededFalse();

    long countByInvariantsPassedTrue();

    @Query("SELECT a FROM AuditRecordEntity a WHERE " +
            "(:search IS NULL OR LOWER(a.conversationId) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "  OR LOWER(a.agentId) LIKE LOWER(CONCAT('%', :search, '%'))) AND " +
            "(:aiSuccess IS NULL OR a.aiAnalysisSucceeded = :aiSuccess)")
    Page<AuditRecordEntity> searchAuditRecords(
            @Param("search") String search,
            @Param("aiSuccess") Boolean aiSuccess,
            Pageable pageable);
}
