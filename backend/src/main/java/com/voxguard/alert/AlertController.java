package com.voxguard.alert;

import com.voxguard.common.PagedResponse;
import com.voxguard.common.Severity;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/alerts")
public class AlertController {

    private final AlertService alertService;

    public AlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<AlertDtos.AlertResponse>> listAlerts(
            @RequestParam(required = false) AlertStatus status,
            @RequestParam(required = false) Severity severity,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(alertService.search(status, severity, search, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AlertDtos.AlertDetailResponse> getAlert(@PathVariable UUID id) {
        return ResponseEntity.ok(alertService.getDetail(id));
    }

    @PostMapping("/{id}/assign")
    public ResponseEntity<AlertDtos.AlertResponse> assignAlert(
            @PathVariable UUID id,
            @Valid @RequestBody AlertDtos.AssignAlertRequest request,
            Authentication auth) {
        return ResponseEntity.ok(alertService.assign(id, request.assignee(), request.note(), actor(auth)));
    }

    @PostMapping("/{id}/acknowledge")
    public ResponseEntity<AlertDtos.AlertResponse> acknowledgeAlert(
            @PathVariable UUID id,
            @RequestBody(required = false) AlertDtos.ActionAlertRequest request,
            Authentication auth) {
        String note = request != null ? request.note() : null;
        return ResponseEntity.ok(alertService.acknowledge(id, note, actor(auth)));
    }

    @PostMapping("/{id}/escalate")
    public ResponseEntity<AlertDtos.AlertResponse> escalateAlert(
            @PathVariable UUID id,
            @RequestBody(required = false) AlertDtos.ActionAlertRequest request,
            Authentication auth) {
        String note = request != null ? request.note() : null;
        return ResponseEntity.ok(alertService.escalate(id, note, actor(auth)));
    }

    @PostMapping("/{id}/resolve")
    public ResponseEntity<AlertDtos.AlertResponse> resolveAlert(
            @PathVariable UUID id,
            @RequestBody(required = false) AlertDtos.ActionAlertRequest request,
            Authentication auth) {
        String note = request != null ? request.note() : null;
        return ResponseEntity.ok(alertService.resolve(id, note, actor(auth)));
    }

    @PostMapping("/{id}/notes")
    public ResponseEntity<AlertDtos.AlertResponse> addNote(
            @PathVariable UUID id,
            @RequestBody AlertDtos.ActionAlertRequest request,
            Authentication auth) {
        return ResponseEntity.ok(alertService.addNote(id, request != null ? request.note() : "", actor(auth)));
    }

    private String actor(Authentication auth) {
        return auth != null ? auth.getName() : "analyst";
    }
}
