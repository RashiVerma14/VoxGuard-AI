package com.voxguard.audit;

import com.voxguard.common.PagedResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;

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
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        Page<AuditRecordEntity> res = auditRepository.searchAuditRecords(
                cleanSearch,
                aiSuccess,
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
