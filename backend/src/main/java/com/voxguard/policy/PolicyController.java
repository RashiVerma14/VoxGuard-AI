package com.voxguard.policy;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/policies")
public class PolicyController {

    private final PolicyService policyService;

    public PolicyController(PolicyService policyService) {
        this.policyService = policyService;
    }

    @GetMapping
    public ResponseEntity<List<PolicyDtos.PolicyResponse>> listPolicies() {
        return ResponseEntity.ok(policyService.listAll());
    }

    @GetMapping("/{policyCode}/versions")
    public ResponseEntity<List<PolicyDtos.PolicyVersionResponse>> getVersions(@PathVariable String policyCode) {
        return ResponseEntity.ok(policyService.getVersions(policyCode));
    }

    @PostMapping
    public ResponseEntity<PolicyDtos.PolicyResponse> createPolicy(
            @Valid @RequestBody PolicyDtos.PolicyCreateRequest request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "admin";
        return ResponseEntity.status(HttpStatus.CREATED).body(policyService.createPolicy(request, actor));
    }

    @PutMapping("/{policyCode}")
    public ResponseEntity<PolicyDtos.PolicyResponse> updatePolicy(
            @PathVariable String policyCode,
            @Valid @RequestBody PolicyDtos.PolicyUpdateRequest request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "admin";
        return ResponseEntity.ok(policyService.updatePolicy(policyCode, request, actor));
    }

    @PatchMapping("/{policyCode}/status")
    public ResponseEntity<PolicyDtos.PolicyResponse> toggleStatus(
            @PathVariable String policyCode,
            @RequestBody PolicyDtos.PolicyStatusRequest request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "admin";
        return ResponseEntity.ok(policyService.setEnabled(policyCode, request.enabled(), actor));
    }
}
