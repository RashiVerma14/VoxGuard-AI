package com.voxguard.policy;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.voxguard.common.JsonUtils;
import com.voxguard.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class PolicyService {

    private final PolicyRepository policyRepository;
    private final PolicyVersionRepository versionRepository;
    private final ObjectMapper objectMapper;

    public PolicyService(PolicyRepository policyRepository,
                         PolicyVersionRepository versionRepository,
                         ObjectMapper objectMapper) {
        this.policyRepository = policyRepository;
        this.versionRepository = versionRepository;
        this.objectMapper = objectMapper;
    }

    public List<PolicyDtos.PolicyResponse> listAll() {
        return policyRepository.findAllByOrderByPolicyCodeAsc().stream().map(this::toDto).toList();
    }

    public List<PolicyEntity> getActivePolicyEntities() {
        return policyRepository.findByEnabledTrueOrderByPolicyCodeAsc();
    }

    public int getAggregatePolicyBundleVersion() {
        return policyRepository.findAllByOrderByPolicyCodeAsc().stream()
                .mapToInt(PolicyEntity::getVersion)
                .sum();
    }

    public List<PolicyDtos.PolicyVersionResponse> getVersions(String policyCode) {
        if (policyRepository.findByPolicyCode(policyCode).isEmpty()) {
            throw new ResourceNotFoundException("Policy not found: " + policyCode);
        }
        return versionRepository.findByPolicyCodeOrderByVersionDesc(policyCode).stream()
                .map(this::toVersionDto)
                .toList();
    }

    @Transactional
    public PolicyDtos.PolicyResponse createPolicy(PolicyDtos.PolicyCreateRequest request, String actor) {
        if (policyRepository.findByPolicyCode(request.policyCode().trim()).isPresent()) {
            throw new IllegalArgumentException("Policy already exists: " + request.policyCode());
        }
        PolicyEntity policy = new PolicyEntity();
        policy.setPolicyCode(request.policyCode().trim().toUpperCase());
        policy.setName(request.name().trim());
        policy.setDescription(request.description().trim());
        policy.setCategory(request.category());
        policy.setSeverity(request.severity());
        policy.setRuleConfigurationJson(JsonUtils.toJson(request.ruleConfiguration()));
        policy.setEscalationRequired(request.escalationRequired());
        policy.setDeterministicEnforced(request.deterministicEnforced());
        policy.setEnabled(request.enabled());
        policy.setVersion(1);
        policyRepository.save(policy);
        saveVersionSnapshot(policy, actor);
        return toDto(policy);
    }

    @Transactional
    public PolicyDtos.PolicyResponse updatePolicy(String policyCode, PolicyDtos.PolicyUpdateRequest request, String actor) {
        PolicyEntity policy = policyRepository.findByPolicyCode(policyCode)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found: " + policyCode));

        policy.setName(request.name().trim());
        policy.setDescription(request.description().trim());
        policy.setCategory(request.category());
        policy.setSeverity(request.severity());
        policy.setRuleConfigurationJson(JsonUtils.toJson(request.ruleConfiguration()));
        policy.setEscalationRequired(request.escalationRequired());
        policy.setDeterministicEnforced(request.deterministicEnforced());
        policy.setEnabled(request.enabled());
        policy.setVersion(policy.getVersion() + 1);
        policy.setUpdatedAt(Instant.now());

        policyRepository.save(policy);
        saveVersionSnapshot(policy, actor);
        return toDto(policy);
    }

    @Transactional
    public PolicyDtos.PolicyResponse setEnabled(String policyCode, boolean enabled, String actor) {
        PolicyEntity policy = policyRepository.findByPolicyCode(policyCode)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found: " + policyCode));
        policy.setEnabled(enabled);
        policy.setVersion(policy.getVersion() + 1);
        policy.setUpdatedAt(Instant.now());
        policyRepository.save(policy);
        saveVersionSnapshot(policy, actor);
        return toDto(policy);
    }

    @Transactional
    public void recordPolicyMatch(String policyCode) {
        policyRepository.findByPolicyCode(policyCode).ifPresent(p -> {
            p.setMatchCount(p.getMatchCount() + 1);
            policyRepository.save(p);
        });
    }

    private void saveVersionSnapshot(PolicyEntity policy, String actor) {
        PolicyVersionEntity ver = new PolicyVersionEntity();
        ver.setPolicyCode(policy.getPolicyCode());
        ver.setVersion(policy.getVersion());
        ver.setName(policy.getName());
        ver.setDescription(policy.getDescription());
        ver.setCategory(policy.getCategory());
        ver.setSeverity(policy.getSeverity());
        ver.setRuleConfigurationJson(policy.getRuleConfigurationJson());
        ver.setEscalationRequired(policy.isEscalationRequired());
        ver.setDeterministicEnforced(policy.isDeterministicEnforced());
        ver.setEnabled(policy.isEnabled());
        ver.setUpdatedBy(actor != null ? actor : "system");
        versionRepository.save(ver);
    }

    private PolicyDtos.PolicyResponse toDto(PolicyEntity p) {
        return new PolicyDtos.PolicyResponse(
                p.getPolicyCode(),
                p.getName(),
                p.getDescription(),
                p.getCategory(),
                p.getSeverity(),
                parseMap(p.getRuleConfigurationJson()),
                p.isEscalationRequired(),
                p.isDeterministicEnforced(),
                p.getVersion(),
                p.isEnabled(),
                p.getMatchCount(),
                p.getCreatedAt(),
                p.getUpdatedAt()
        );
    }

    private PolicyDtos.PolicyVersionResponse toVersionDto(PolicyVersionEntity v) {
        return new PolicyDtos.PolicyVersionResponse(
                v.getPolicyCode(),
                v.getVersion(),
                v.getName(),
                v.getDescription(),
                v.getCategory(),
                v.getSeverity(),
                parseMap(v.getRuleConfigurationJson()),
                v.isEscalationRequired(),
                v.isDeterministicEnforced(),
                v.isEnabled(),
                v.getUpdatedBy(),
                v.getCreatedAt()
        );
    }

    private Map<String, Object> parseMap(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }
}
