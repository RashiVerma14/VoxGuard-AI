package com.voxguard.alert;

import com.voxguard.analysis.SafetyFindingEntity;
import com.voxguard.analysis.SafetyFindingRepository;
import com.voxguard.common.PagedResponse;
import com.voxguard.common.PiiMasker;
import com.voxguard.common.Severity;
import com.voxguard.conversation.ConversationRepository;
import com.voxguard.exception.ResourceNotFoundException;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class AlertService {

    private final SafetyAlertRepository alertRepository;
    private final AlertHistoryRepository historyRepository;
    private final SafetyFindingRepository findingRepository;
    private final ConversationRepository conversationRepository;

    public AlertService(SafetyAlertRepository alertRepository,
                        AlertHistoryRepository historyRepository,
                        SafetyFindingRepository findingRepository,
                        ConversationRepository conversationRepository) {
        this.alertRepository = alertRepository;
        this.historyRepository = historyRepository;
        this.findingRepository = findingRepository;
        this.conversationRepository = conversationRepository;
    }

    @Transactional
    public SafetyAlertEntity createOrSuppressAlert(String agentId, SafetyFindingEntity finding) {
        String suppressionKey = finding.getConversationId() + ":" + finding.getPolicyId() + ":" + finding.getCategory().name();
        var existingOpt = alertRepository.findBySuppressionKey(suppressionKey);
        if (existingOpt.isPresent()) {
            SafetyAlertEntity existing = existingOpt.get();
            existing.setOccurrenceCount(existing.getOccurrenceCount() + 1);
            existing.setUpdatedAt(Instant.now());
            return alertRepository.save(existing);
        }

        SafetyAlertEntity alert = new SafetyAlertEntity();
        alert.setSuppressionKey(suppressionKey);
        alert.setConversationId(finding.getConversationId());
        alert.setAgentId(agentId);
        alert.setPolicyId(finding.getPolicyId());
        alert.setCategory(finding.getCategory());
        alert.setSeverity(finding.getSeverity());
        alert.setStatus(AlertStatus.OPEN);
        alert.setPriorityRank(finding.getSeverity().getRank());
        alert.setTitle(finding.getSeverity().name() + " " + finding.getCategory().name() + " on " + agentId);
        alert.setDescription(PiiMasker.maskSensitiveData(finding.getExplanation() + " | Evidence: " + finding.getEvidence()));
        if (finding.getSeverity() == Severity.CRITICAL) {
            alert.setEscalationLevel(1);
        }

        SafetyAlertEntity saved = alertRepository.save(alert);
        recordHistory(saved.getId(), "voxguard-engine", "CREATED", null, AlertStatus.OPEN.name(),
                "Automatically triggered by " + finding.getSourceEngine() + " under " + finding.getPolicyId()
                        + " v" + finding.getPolicyVersion());
        return saved;
    }

    public PagedResponse<AlertDtos.AlertResponse> search(AlertStatus status, Severity severity, String search, int page, int size) {
        Specification<SafetyAlertEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (severity != null) {
                predicates.add(cb.equal(root.get("severity"), severity));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("conversationId")), pattern),
                        cb.like(cb.lower(root.get("agentId")), pattern),
                        cb.like(cb.lower(root.get("title")), pattern)
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<SafetyAlertEntity> result = alertRepository.findAll(
                spec,
                PageRequest.of(page, size, Sort.by(Sort.Order.desc("priorityRank"), Sort.Order.desc("createdAt")))
        );
        return PagedResponse.from(result.map(this::toDto));
    }

    public AlertDtos.AlertDetailResponse getDetail(UUID alertId) {
        SafetyAlertEntity alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found: " + alertId));
        List<AlertDtos.AlertHistoryResponse> history = historyRepository.findByAlertIdOrderByCreatedAtAsc(alertId)
                .stream()
                .map(h -> new AlertDtos.AlertHistoryResponse(
                        h.getId(), h.getAlertId(), h.getActor(), h.getAction(),
                        h.getFromStatus(), h.getToStatus(), h.getNote(), h.getCreatedAt()))
                .toList();
        return new AlertDtos.AlertDetailResponse(toDto(alert), history);
    }

    @Transactional
    public AlertDtos.AlertResponse assign(UUID alertId, String assignee, String note, String actor) {
        SafetyAlertEntity alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found: " + alertId));
        alert.setAssignedTo(assignee.trim());
        alert.setUpdatedAt(Instant.now());
        alertRepository.save(alert);
        recordHistory(alert.getId(), actor, "ASSIGNED", alert.getStatus().name(), alert.getStatus().name(),
                "Assigned to " + assignee + (note != null && !note.isBlank() ? " — " + note : ""));
        return toDto(alert);
    }

    @Transactional
    public AlertDtos.AlertResponse acknowledge(UUID alertId, String note, String actor) {
        SafetyAlertEntity alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found: " + alertId));
        String prev = alert.getStatus().name();
        if (alert.getStatus() == AlertStatus.OPEN || alert.getStatus() == AlertStatus.ESCALATED) {
            alert.setStatus(AlertStatus.ACKNOWLEDGED);
        }
        if (alert.getAssignedTo() == null) {
            alert.setAssignedTo(actor);
        }
        alert.setAcknowledgedAt(Instant.now());
        alert.setUpdatedAt(Instant.now());
        alertRepository.save(alert);
        recordHistory(alert.getId(), actor, "ACKNOWLEDGED", prev, alert.getStatus().name(),
                note != null && !note.isBlank() ? note : "Alert acknowledged for investigation");
        return toDto(alert);
    }

    @Transactional
    public AlertDtos.AlertResponse escalate(UUID alertId, String note, String actor) {
        SafetyAlertEntity alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found: " + alertId));
        String prev = alert.getStatus().name();
        alert.setStatus(AlertStatus.ESCALATED);
        alert.setEscalationLevel(alert.getEscalationLevel() + 1);
        alert.setUpdatedAt(Instant.now());
        alertRepository.save(alert);
        recordHistory(alert.getId(), actor, "ESCALATED", prev, AlertStatus.ESCALATED.name(),
                note != null && !note.isBlank() ? note : "Escalated to Tier-2 Compliance Incident Lead");
        return toDto(alert);
    }

    @Transactional
    public AlertDtos.AlertResponse resolve(UUID alertId, String note, String actor) {
        SafetyAlertEntity alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found: " + alertId));
        String prev = alert.getStatus().name();
        alert.setStatus(AlertStatus.RESOLVED);
        alert.setResolvedAt(Instant.now());
        alert.setUpdatedAt(Instant.now());
        alertRepository.save(alert);

        // Mark matching findings resolved and update conversation unresolvedCriticalCount
        List<SafetyFindingEntity> findings = findingRepository
                .findByConversationIdOrderBySeverityDescCreatedAtAsc(alert.getConversationId());
        for (SafetyFindingEntity f : findings) {
            if (f.getPolicyId().equals(alert.getPolicyId()) && f.getCategory() == alert.getCategory()) {
                f.setResolved(true);
                findingRepository.save(f);
            }
        }
        long remainingCritical = findingRepository.countByConversationIdAndSeverityAndResolvedFalse(
                alert.getConversationId(), Severity.CRITICAL);
        conversationRepository.findByConversationId(alert.getConversationId()).ifPresent(conv -> {
            conv.setUnresolvedCriticalCount((int) remainingCritical);
            conversationRepository.save(conv);
        });

        recordHistory(alert.getId(), actor, "RESOLVED", prev, AlertStatus.RESOLVED.name(),
                note != null && !note.isBlank() ? note : "Incident investigated and resolved");
        return toDto(alert);
    }

    @Transactional
    public AlertDtos.AlertResponse addNote(UUID alertId, String note, String actor) {
        SafetyAlertEntity alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found: " + alertId));
        alert.setUpdatedAt(Instant.now());
        alertRepository.save(alert);
        recordHistory(alert.getId(), actor, "INVESTIGATION_NOTE", alert.getStatus().name(), alert.getStatus().name(), note);
        return toDto(alert);
    }

    private void recordHistory(UUID alertId, String actor, String action, String fromStatus, String toStatus, String note) {
        AlertHistoryEntity entry = new AlertHistoryEntity();
        entry.setAlertId(alertId);
        entry.setActor(actor != null ? actor : "system");
        entry.setAction(action);
        entry.setFromStatus(fromStatus);
        entry.setToStatus(toStatus);
        entry.setNote(note);
        historyRepository.save(entry);
    }

    private AlertDtos.AlertResponse toDto(SafetyAlertEntity a) {
        return new AlertDtos.AlertResponse(
                a.getId(), a.getConversationId(), a.getAgentId(), a.getPolicyId(),
                a.getCategory(), a.getSeverity(), a.getStatus(), a.getPriorityRank(),
                a.getTitle(), a.getDescription(), a.getAssignedTo(), a.getEscalationLevel(),
                a.getOccurrenceCount(), a.getCreatedAt(), a.getUpdatedAt(),
                a.getAcknowledgedAt(), a.getResolvedAt()
        );
    }
}
