package com.voxguard.ingestion;

import com.voxguard.dashboard.SyntheticDemoDataService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/ingestion")
public class IngestionController {

    private final IngestionService ingestionService;
    private final SyntheticDemoDataService simulationService;

    public IngestionController(IngestionService ingestionService,
                               SyntheticDemoDataService simulationService) {
        this.ingestionService = ingestionService;
        this.simulationService = simulationService;
    }

    @PostMapping("/conversations")
    public ResponseEntity<IngestionDtos.IngestResponse> ingestSingle(
            @Valid @RequestBody IngestionDtos.ConversationIngestRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestParam(defaultValue = "false") boolean simulateAiFailure) {
        var res = ingestionService.ingestConversation(request, idempotencyKey, simulateAiFailure);
        return ResponseEntity.status(res.duplicate() ? HttpStatus.OK : HttpStatus.ACCEPTED).body(res);
    }

    @PostMapping("/conversations/batch")
    public ResponseEntity<IngestionDtos.BatchIngestResponse> ingestBatch(
            @Valid @RequestBody IngestionDtos.BatchIngestRequest request,
            @RequestParam(defaultValue = "false") boolean simulateAiFailure) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ingestionService.ingestBatch(request, simulateAiFailure));
    }

    @PostMapping("/events")
    public ResponseEntity<IngestionDtos.EventIngestResponse> ingestEvent(
            @Valid @RequestBody IngestionDtos.ConversationEventRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ingestionService.ingestEvent(request));
    }

    @PostMapping("/simulate")
    public ResponseEntity<Map<String, Object>> simulate(
            @Valid @RequestBody(required = false) IngestionDtos.SimulateRequest request) {
        int count = request != null && request.count() > 0 ? request.count() : 5;
        boolean includeAdv = request == null || request.includeAdversarial();
        boolean simFailure = request != null && request.simulateAiFailure();
        List<String> ids = simulationService.simulateIncomingTraffic(count, includeAdv, simFailure);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "simulatedCount", ids.size(),
                "conversationIds", ids,
                "includeAdversarial", includeAdv,
                "simulateAiFailure", simFailure
        ));
    }
}
