package com.voxguard.anomaly;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/anomalies")
public class AnomalyController {

    private final AnomalyDetectionService anomalyService;

    public AnomalyController(AnomalyDetectionService anomalyService) {
        this.anomalyService = anomalyService;
    }

    @GetMapping
    public ResponseEntity<AnomalyDtos.AnomalyReport> getAnomalies() {
        return ResponseEntity.ok(anomalyService.evaluateAnomalies());
    }
}
