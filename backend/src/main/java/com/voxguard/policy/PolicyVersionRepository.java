package com.voxguard.policy;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PolicyVersionRepository extends JpaRepository<PolicyVersionEntity, UUID> {
    List<PolicyVersionEntity> findByPolicyCodeOrderByVersionDesc(String policyCode);
}
