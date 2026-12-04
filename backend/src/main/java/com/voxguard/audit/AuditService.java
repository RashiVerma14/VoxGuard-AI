package com.voxguard.audit;

import com.voxguard.common.PagedResponse;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class AuditService {

    private final AuditRecordRepository auditRepository;

    public AuditService(AuditRecordRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    public AuditRecordEntity save(AuditRecordEntity record) {
        return auditRepository.save(record);
    }

    public PagedResponse<AuditDtos.AuditRecordResponse> search(String search, Boolean aiSuccess, int page, int size) {
        Specification<AuditRecordEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("conversationId")), pattern),
                        cb.like(cb.lower(root.get("agentId")), pattern)
                ));
            }
            if (aiSuccess != null) {
                predicates.add(cb.equal(root.get("aiAnalysisSucceeded"), aiSuccess));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<AuditRecordEntity> res = auditRepository.findAll(
                spec,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "analyzedAt"))
        );
        return PagedResponse.from(res.map(this::toDto));
    }

    public List<AuditDtos.AuditRecordResponse> getByConversation(String conversationId) {
        return auditRepository.findByConversationIdOrderByAnalyzedAtDesc(conversationId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    private AuditDtos.AuditRecordResponse toDto(AuditRecordEntity a) {
        return new AuditDtos.AuditRecordResponse(
                a.getId(), a.getConversationId(), a.getAgentId(), a.getAnalyzedAt(),
                a.getPolicyBundleVersion(), a.getAiProvider(), a.getAiModel(),
                a.isRuleEngineExecuted(), a.isAiAnalysisSucceeded(),
                a.getRuleEngineResultsJson(), a.getLlmFindingsJson(),
                a.getFinalRiskScore(), a.getProcessingStatus(), a.getAnalysisOutcome(),
                a.getProcessingDurationMs(), a.getAttemptNumber(), a.getErrorDetails(),
                a.isInvariantsPassed(), a.getInvariantReportJson()
        );
    }
}
