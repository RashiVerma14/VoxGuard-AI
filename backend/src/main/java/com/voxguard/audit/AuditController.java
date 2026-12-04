package com.voxguard.audit;

import com.voxguard.common.PagedResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/audit")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<AuditDtos.AuditRecordResponse>> listAuditRecords(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean aiSuccess,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(auditService.search(search, aiSuccess, page, size));
    }

    @GetMapping("/conversation/{conversationId}")
    public ResponseEntity<List<AuditDtos.AuditRecordResponse>> byConversation(@PathVariable String conversationId) {
        return ResponseEntity.ok(auditService.getByConversation(conversationId));
    }
}
