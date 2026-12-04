package com.voxguard.analysis;

import com.voxguard.common.Severity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface SafetyFindingRepository extends JpaRepository<SafetyFindingEntity, UUID> {

    List<SafetyFindingEntity> findByConversationIdOrderBySeverityDescCreatedAtAsc(String conversationId);

    boolean existsByDedupKey(String dedupKey);

    long countByConversationIdAndSeverityAndResolvedFalse(String conversationId, Severity severity);

    @Query("SELECT f.category, COUNT(f) FROM SafetyFindingEntity f GROUP BY f.category ORDER BY COUNT(f) DESC")
    List<Object[]> countByCategory();

    @Query("SELECT f.policyId, COUNT(f) FROM SafetyFindingEntity f GROUP BY f.policyId ORDER BY COUNT(f) DESC")
    List<Object[]> countByPolicy();
}
