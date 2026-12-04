package com.voxguard.dashboard;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1")
public class DashboardController {

    private final DashboardService dashboardService;
    private final SyntheticDemoDataService evaluationService;
    private final LiveEventBroadcaster broadcaster;

    public DashboardController(DashboardService dashboardService,
                               SyntheticDemoDataService evaluationService,
                               LiveEventBroadcaster broadcaster) {
        this.dashboardService = dashboardService;
        this.evaluationService = evaluationService;
        this.broadcaster = broadcaster;
    }

    @GetMapping("/dashboard/overview")
    public ResponseEntity<DashboardDtos.OverviewMetrics> getOverview() {
        return ResponseEntity.ok(dashboardService.getOverview());
    }

    @GetMapping("/system/health")
    public ResponseEntity<DashboardDtos.SystemHealthResponse> getSystemHealth() {
        return ResponseEntity.ok(dashboardService.getSystemHealth());
    }

    @PostMapping("/evaluation/run")
    public ResponseEntity<DashboardDtos.EvaluationMetrics> runEvaluation() {
        return ResponseEntity.ok(evaluationService.runLabeledEvaluation());
    }

    @GetMapping(value = "/stream/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamEvents() {
        return broadcaster.subscribe();
    }
}
