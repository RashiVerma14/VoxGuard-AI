package com.voxguard.conversation;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.voxguard.analysis.SafetyFindingEntity;
import com.voxguard.analysis.SafetyFindingRepository;
import com.voxguard.common.AnalysisOutcome;
import com.voxguard.common.PagedResponse;
import com.voxguard.common.PiiMasker;
import com.voxguard.common.Severity;
import com.voxguard.exception.ResourceNotFoundException;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final SafetyFindingRepository findingRepository;
    private final ObjectMapper objectMapper;

    public ConversationService(ConversationRepository conversationRepository,
                               SafetyFindingRepository findingRepository,
                               ObjectMapper objectMapper) {
        this.conversationRepository = conversationRepository;
        this.findingRepository = findingRepository;
        this.objectMapper = objectMapper;
    }

    public PagedResponse<ConversationDtos.ConversationSummary> search(
            String agentId,
            Severity severity,
            AnalysisOutcome outcome,
            Instant fromTime,
            Instant toTime,
            String search,
            int page,
            int size) {
        Specification<ConversationEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (agentId != null && !agentId.isBlank()) {
                predicates.add(cb.equal(root.get("agentId"), agentId.trim()));
            }
            if (severity != null) {
                predicates.add(cb.equal(root.get("highestSeverity"), severity));
            }
            if (outcome != null) {
                predicates.add(cb.equal(root.get("analysisOutcome"), outcome));
            }
            if (fromTime != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("conversationTimestamp"), fromTime));
            }
            if (toTime != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("conversationTimestamp"), toTime));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("conversationId")), pattern),
                        cb.like(cb.lower(root.get("agentId")), pattern),
                        cb.like(cb.lower(root.get("transcript")), pattern)
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<ConversationEntity> result = conversationRepository.findAll(
                spec,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "conversationTimestamp"))
        );
        return PagedResponse.from(result.map(this::toSummary));
    }

    public ConversationDtos.ConversationDetail getDetail(String conversationId, boolean maskTranscript) {
        ConversationEntity c = conversationRepository.findByConversationId(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found: " + conversationId));
        List<SafetyFindingEntity> findings = findingRepository.findByConversationIdOrderBySeverityDescCreatedAtAsc(conversationId);
        return toDetail(c, findings, maskTranscript);
    }

    public List<ConversationDtos.AgentMetricDto> getAgentMetrics() {
        return conversationRepository.aggregateAgentMetrics().stream()
                .map(row -> {
                    String agentId = (String) row[0];
                    long totalCalls = ((Number) row[1]).longValue();
                    double avgRisk = Math.round(((Number) row[2]).doubleValue() * 100.0) / 100.0;
                    double safetyScore = Math.max(0.0, Math.round((100.0 - avgRisk) * 100.0) / 100.0);
                    long totalViolations = ((Number) row[3]).longValue();
                    long criticalViolations = ((Number) row[4]).longValue();
                    return new ConversationDtos.AgentMetricDto(
                            agentId, totalCalls, avgRisk, safetyScore, totalViolations, criticalViolations
                    );
                })
                .toList();
    }

    private ConversationDtos.ConversationSummary toSummary(ConversationEntity c) {
        return new ConversationDtos.ConversationSummary(
                c.getConversationId(),
                c.getAgentId(),
                PiiMasker.maskCustomerReference(c.getCustomerId()),
                c.getConversationTimestamp(),
                c.getChannel(),
                c.getSentiment(),
                c.getDurationSeconds(),
                c.getProcessingStatus(),
                c.getAnalysisOutcome(),
                c.getRiskScore(),
                c.getHighestSeverity(),
                c.getViolationCount(),
                c.getCriticalViolationCount(),
                c.getAiProviderUsed(),
                c.getPolicyVersionApplied(),
                c.getAnalyzedAt()
        );
    }

    private ConversationDtos.ConversationDetail toDetail(
            ConversationEntity c,
            List<SafetyFindingEntity> findings,
            boolean maskTranscript) {
        String transcript = maskTranscript ? PiiMasker.maskSensitiveData(c.getTranscript()) : c.getTranscript();
        List<ConversationDtos.FindingSummary> findingDtos = findings.stream()
                .map(f -> new ConversationDtos.FindingSummary(
                        f.getId().toString(),
                        f.getCategory().name(),
                        f.getSeverity(),
                        f.getConfidence(),
                        maskTranscript ? PiiMasker.maskSensitiveData(f.getEvidence()) : f.getEvidence(),
                        f.getExplanation(),
                        f.getPolicyId(),
                        f.getPolicyVersion(),
                        f.getRecommendedAction(),
                        f.getSourceEngine(),
                        f.isVerifiedInTranscript(),
                        f.isResolved()
                ))
                .toList();

        return new ConversationDtos.ConversationDetail(
                c.getConversationId(),
                c.getAgentId(),
                maskTranscript ? PiiMasker.maskCustomerReference(c.getCustomerId()) : c.getCustomerId(),
                c.getConversationTimestamp(),
                c.getChannel(),
                transcript,
                maskTranscript,
                parseEvents(c.getConversationEventsJson()),
                parseAgentResponses(c.getAgentResponsesJson()),
                parseMetadata(c.getMetadataJson()),
                c.getSentiment(),
                c.getDurationSeconds(),
                c.getProcessingStatus(),
                c.getAnalysisOutcome(),
                c.getRiskScore(),
                c.getHighestSeverity(),
                c.getViolationCount(),
                c.getCriticalViolationCount(),
                c.getAiProviderUsed(),
                c.getAiModelUsed(),
                c.getPolicyVersionApplied(),
                c.getCreatedAt(),
                c.getAnalyzedAt(),
                findingDtos
        );
    }

    private List<Map<String, Object>> parseEvents(String json) {
        try {
            if (json == null || json.isBlank()) return List.of();
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private List<String> parseAgentResponses(String json) {
        try {
            if (json == null || json.isBlank()) return List.of();
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private Map<String, Object> parseMetadata(String json) {
        try {
            if (json == null || json.isBlank()) return Map.of();
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }
}
