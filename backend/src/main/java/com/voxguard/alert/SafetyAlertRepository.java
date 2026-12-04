package com.voxguard.alert;

import com.voxguard.common.Severity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SafetyAlertRepository extends JpaRepository<SafetyAlertEntity, UUID> {

    Optional<SafetyAlertEntity> findBySuppressionKey(String suppressionKey);

    List<SafetyAlertEntity> findByConversationId(String conversationId);

    long countByStatusIn(List<AlertStatus> statuses);

    long countBySeverityAndStatusIn(Severity severity, List<AlertStatus> statuses);

    @Query("SELECT a FROM SafetyAlertEntity a WHERE " +
            "(:status IS NULL OR a.status = :status) AND " +
            "(:severity IS NULL OR a.severity = :severity) AND " +
            "(:search IS NULL OR LOWER(a.conversationId) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "  OR LOWER(a.agentId) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "  OR LOWER(a.title) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<SafetyAlertEntity> searchAlerts(
            @Param("status") AlertStatus status,
            @Param("severity") Severity severity,
            @Param("search") String search,
            Pageable pageable);
}
