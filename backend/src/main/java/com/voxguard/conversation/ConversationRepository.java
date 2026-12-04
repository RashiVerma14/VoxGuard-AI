package com.voxguard.conversation;

import com.voxguard.common.AnalysisOutcome;
import com.voxguard.common.ProcessingStatus;
import com.voxguard.common.Severity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConversationRepository extends JpaRepository<ConversationEntity, UUID>,
        JpaSpecificationExecutor<ConversationEntity> {

    Optional<ConversationEntity> findByConversationId(String conversationId);

    Optional<ConversationEntity> findByIdempotencyKey(String idempotencyKey);

    boolean existsByConversationId(String conversationId);

    long countByProcessingStatus(ProcessingStatus status);

    long countByAnalysisOutcome(AnalysisOutcome outcome);

    long countByHighestSeverity(Severity severity);

    long countByRiskScoreGreaterThanEqual(double threshold);

    @Query("SELECT COALESCE(AVG(c.riskScore), 0.0) FROM ConversationEntity c WHERE c.processingStatus = 'COMPLETED'")
    double averageRiskScore();

    @Query("SELECT c.agentId, COUNT(c), COALESCE(AVG(c.riskScore), 0.0), SUM(c.violationCount), SUM(c.criticalViolationCount) " +
            "FROM ConversationEntity c GROUP BY c.agentId ORDER BY AVG(c.riskScore) DESC")
    List<Object[]> aggregateAgentMetrics();

    @Query("SELECT c FROM ConversationEntity c WHERE " +
            "(:agentId IS NULL OR c.agentId = :agentId) AND " +
            "(:severity IS NULL OR c.highestSeverity = :severity) AND " +
            "(:outcome IS NULL OR c.analysisOutcome = :outcome) AND " +
            "(:fromTime IS NULL OR c.conversationTimestamp >= :fromTime) AND " +
            "(:toTime IS NULL OR c.conversationTimestamp <= :toTime) AND " +
            "(:search IS NULL OR LOWER(c.conversationId) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "  OR LOWER(c.agentId) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "  OR LOWER(c.transcript) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<ConversationEntity> searchConversations(
            @Param("agentId") String agentId,
            @Param("severity") Severity severity,
            @Param("outcome") AnalysisOutcome outcome,
            @Param("fromTime") Instant fromTime,
            @Param("toTime") Instant toTime,
            @Param("search") String search,
            Pageable pageable);

    List<ConversationEntity> findByConversationTimestampAfterOrderByConversationTimestampAsc(Instant after);
}
