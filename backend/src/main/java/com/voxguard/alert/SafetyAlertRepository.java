package com.voxguard.alert;

import com.voxguard.common.Severity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SafetyAlertRepository extends JpaRepository<SafetyAlertEntity, UUID>,
        JpaSpecificationExecutor<SafetyAlertEntity> {

    Optional<SafetyAlertEntity> findBySuppressionKey(String suppressionKey);

    List<SafetyAlertEntity> findByConversationId(String conversationId);

    long countByStatusIn(List<AlertStatus> statuses);

    long countBySeverityAndStatusIn(Severity severity, List<AlertStatus> statuses);
}
