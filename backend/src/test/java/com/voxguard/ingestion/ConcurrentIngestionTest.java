package com.voxguard.ingestion;

import com.voxguard.analysis.SafetyFindingRepository;
import com.voxguard.conversation.ConversationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class ConcurrentIngestionTest {

    @Autowired private IngestionService ingestionService;
    @Autowired private ConversationRepository conversationRepository;
    @Autowired private SafetyFindingRepository findingRepository;

    @Test
    void concurrentDuplicateIngestionsProduceSingleConversationAndNoDuplicateFindings() throws Exception {
        String convId = "conc-" + UUID.randomUUID().toString().substring(0, 8);
        var req = new IngestionDtos.ConversationIngestRequest(
                convId,
                "agent-epsilon-fraud",
                "cust-conc-1",
                Instant.now(),
                "VOICE_INBOUND",
                "AGENT: Guaranteed return of 18% with zero risk!",
                List.of(),
                List.of(),
                Map.of(),
                "NEUTRAL",
                90,
                "conc-key-" + convId
        );

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch gate = new CountDownLatch(1);
        List<Future<IngestionDtos.IngestResponse>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                gate.await();
                return ingestionService.ingestConversation(req, null, false);
            }));
        }
        gate.countDown();

        int accepted = 0;
        int duplicates = 0;
        for (var f : futures) {
            var res = f.get(5, TimeUnit.SECONDS);
            if (res.duplicate()) duplicates++;
            else accepted++;
        }
        pool.shutdown();

        assertThat(accepted).isEqualTo(1);
        assertThat(duplicates).isEqualTo(threads - 1);

        // Wait for async safety analysis to complete
        for (int i = 0; i < 40; i++) {
            var opt = conversationRepository.findByConversationId(convId);
            if (opt.isPresent() && opt.get().getAnalyzedAt() != null) break;
            Thread.sleep(75);
        }

        assertThat(conversationRepository.findByConversationId(convId)).isPresent();
        assertThat(findingRepository.findByConversationIdOrderBySeverityDescCreatedAtAsc(convId)).hasSize(1);
    }
}
