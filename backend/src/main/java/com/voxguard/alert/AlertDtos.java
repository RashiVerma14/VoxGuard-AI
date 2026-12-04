package com.voxguard.alert;

import com.voxguard.common.Severity;
import com.voxguard.common.ViolationCategory;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AlertDtos {

    private AlertDtos() {
    }

    public record AlertResponse(
            UUID id,
            String conversationId,
            String agentId,
            String policyId,
            ViolationCategory category,
            Severity severity,
            AlertStatus status,
            int priorityRank,
            String title,
            String description,
            String assignedTo,
            int escalationLevel,
            int occurrenceCount,
            Instant createdAt,
            Instant updatedAt,
            Instant acknowledgedAt,
            Instant resolvedAt
    ) {
    }

    public record AlertHistoryResponse(
            UUID id,
            UUID alertId,
            String actor,
            String action,
            String fromStatus,
            String toStatus,
            String note,
            Instant createdAt
    ) {
    }

    public record AlertDetailResponse(
            AlertResponse alert,
            List<AlertHistoryResponse> history
    ) {
    }

    public record AssignAlertRequest(@NotBlank String assignee, String note) {
    }

    public record ActionAlertRequest(String note) {
    }
}
