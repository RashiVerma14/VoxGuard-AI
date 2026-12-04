package com.voxguard.policy;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PolicyRepository extends JpaRepository<PolicyEntity, UUID> {
    Optional<PolicyEntity> findByPolicyCode(String policyCode);
    List<PolicyEntity> findByEnabledTrueOrderByPolicyCodeAsc();
    List<PolicyEntity> findAllByOrderByPolicyCodeAsc();
}
