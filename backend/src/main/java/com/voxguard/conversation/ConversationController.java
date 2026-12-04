package com.voxguard.conversation;

import com.voxguard.common.AnalysisOutcome;
import com.voxguard.common.PagedResponse;
import com.voxguard.common.Severity;
import com.voxguard.ingestion.ConversationAnalysisHandler;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/conversations")
public class ConversationController {

    private final ConversationService conversationService;
    private final ConversationAnalysisHandler analysisHandler;

    public ConversationController(ConversationService conversationService,
                                  ConversationAnalysisHandler analysisHandler) {
        this.conversationService = conversationService;
        this.analysisHandler = analysisHandler;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<ConversationDtos.ConversationSummary>> listConversations(
            @RequestParam(required = false) String agentId,
            @RequestParam(required = false) Severity severity,
            @RequestParam(required = false) AnalysisOutcome outcome,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toTime,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(conversationService.search(agentId, severity, outcome, fromTime, toTime, search, page, size));
    }

    @GetMapping("/{conversationId}")
    public ResponseEntity<ConversationDtos.ConversationDetail> getConversation(
            @PathVariable String conversationId,
            Authentication auth) {
        // VIEWER always receives PII-masked transcripts (Invariant #8)
        boolean isViewer = auth == null || auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_VIEWER"));
        return ResponseEntity.ok(conversationService.getDetail(conversationId, isViewer));
    }

    @GetMapping("/{conversationId}/restricted")
    @PreAuthorize("hasAnyRole('ADMIN', 'ANALYST')")
    public ResponseEntity<ConversationDtos.ConversationDetail> getUnmaskedRestrictedConversation(
            @PathVariable String conversationId) {
        return ResponseEntity.ok(conversationService.getDetail(conversationId, false));
    }

    @PostMapping("/{conversationId}/reanalyze")
    @PreAuthorize("hasAnyRole('ADMIN', 'ANALYST')")
    public ResponseEntity<ConversationDtos.ConversationDetail> reanalyze(
            @PathVariable String conversationId,
            @RequestParam(defaultValue = "false") boolean simulateAiFailure,
            Authentication auth) {
        analysisHandler.processConversation(conversationId, simulateAiFailure, 1);
        return ResponseEntity.ok(conversationService.getDetail(conversationId, false));
    }

    @GetMapping("/agents/metrics")
    public ResponseEntity<List<ConversationDtos.AgentMetricDto>> getAgentMetrics() {
        return ResponseEntity.ok(conversationService.getAgentMetrics());
    }
}
