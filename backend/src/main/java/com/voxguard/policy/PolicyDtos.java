package com.voxguard.policy;

import com.voxguard.common.Severity;
import com.voxguard.common.ViolationCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class PolicyDtos {

    private PolicyDtos() {
    }

    public record PolicyRuleConfig(
            List<String> keywords,
            List<String> regexPatterns,
            boolean agentUtteranceOnly,
            String correctiveAction
    ) {
    }

    public record PolicyCreateRequest(
            @NotBlank String policyCode,
            @NotBlank String name,
            @NotBlank String description,
            @NotNull ViolationCategory category,
            @NotNull Severity severity,
            @NotNull PolicyRuleConfig ruleConfiguration,
            boolean escalationRequired,
            boolean deterministicEnforced,
            boolean enabled
    ) {
    }

    public record PolicyUpdateRequest(
            @NotBlank String name,
            @NotBlank String description,
            @NotNull ViolationCategory category,
            @NotNull Severity severity,
            @NotNull PolicyRuleConfig ruleConfiguration,
            boolean escalationRequired,
            boolean deterministicEnforced,
            boolean enabled
    ) {
    }

    public record PolicyStatusRequest(boolean enabled) {
    }

    public record PolicyResponse(
            String policyCode,
            String name,
            String description,
            ViolationCategory category,
            Severity severity,
            Map<String, Object> ruleConfiguration,
            boolean escalationRequired,
            boolean deterministicEnforced,
            int version,
            boolean enabled,
            long matchCount,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record PolicyVersionResponse(
            String policyCode,
            int version,
            String name,
            String description,
            ViolationCategory category,
            Severity severity,
            Map<String, Object> ruleConfiguration,
            boolean escalationRequired,
            boolean deterministicEnforced,
            boolean enabled,
            String updatedBy,
            Instant createdAt
    ) {
    }
}
