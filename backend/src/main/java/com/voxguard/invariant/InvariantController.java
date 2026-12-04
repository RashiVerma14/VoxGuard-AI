package com.voxguard.invariant;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/invariants")
public class InvariantController {

    private final InvariantVerificationService invariantService;

    public InvariantController(InvariantVerificationService invariantService) {
        this.invariantService = invariantService;
    }

    @GetMapping("/status")
    public ResponseEntity<InvariantDtos.SystemInvariantSummary> getSummary() {
        return ResponseEntity.ok(invariantService.getSystemSummary());
    }

    @GetMapping("/verify/{conversationId}")
    public ResponseEntity<InvariantDtos.InvariantVerificationReport> verifyConversation(@PathVariable String conversationId) {
        return ResponseEntity.ok(invariantService.verifyStoredConversation(conversationId));
    }
}
