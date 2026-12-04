# VoxGuard AI — Safety Invariants

VoxGuard AI enforces ten formal runtime and architectural invariants inside `InvariantVerificationService` (`com.voxguard.invariant`), database unique constraints, and Spring Security filters.

| ID | Invariant | Enforcement Mechanism | Automated Proof |
|---|---|---|---|
| **INV-01** | Every successfully accepted conversation receives a traceable processing & audit record | `SafetyAnalysisOrchestrator` synchronously saves `AuditRecordEntity` linked by `conversationId` | `InvariantVerificationIntegrationTest` |
| **INV-02** | Every detected CRITICAL violation must generate an alert | Orchestrator invokes `AlertService.createOrSuppressAlert` for all CRITICAL findings; `InvariantVerificationService` rejects missing alerts | `InvariantVerificationIntegrationTest` |
| **INV-03** | An alert must never be silently discarded | No delete endpoint exists; every alert writes immutable `AlertHistoryEntity` entries | `InvariantVerificationIntegrationTest` |
| **INV-04** | Reprocessing the same event must not create duplicate findings | Unique SHA-256 `dedupKey` column on `safety_findings` + idempotency check | `InvariantVerificationIntegrationTest` |
| **INV-05** | A conversation cannot be marked `SAFE_NO_VIOLATIONS` when an unresolved CRITICAL violation exists | Explicit fail-closed guard in `SafetyAnalysisOrchestrator` + `InvariantViolationException` in `InvariantVerificationService` | `InvariantVerificationIntegrationTest` |
| **INV-06** | Every finding must reference its source `conversationId`, `policyId`, and `policyVersion > 0` | Non-null DB constraints + `InvariantVerificationService` check | `InvariantVerificationIntegrationTest` |
| **INV-07** | A failed AI provider must not cause deterministic safety checks to be skipped | `DeterministicRuleEngine` executes before and independently of `AiProviderRouter` | `InvariantVerificationIntegrationTest` |
| **INV-08** | Unauthorized users must never access restricted customer transcripts | `SecurityConfig` blocks `VIEWER` on `/restricted`; `ConversationController` masks PII via `PiiMasker` for `VIEWER` | `SecurityAndControllerIntegrationTest`, `InvariantVerificationIntegrationTest` |
| **INV-09** | Invalid or incomplete AI outputs must never be treated as successful safe assessments | `RiskScoringService` maps `!aiSucceeded` to `ANALYSIS_INCOMPLETE` and `AiResponseParser` rejects invalid JSON | `AiResponseParserTest`, `RiskScoringServiceTest`, `InvariantVerificationIntegrationTest` |
| **INV-10** | Processing failures must be retryable without duplicating results | `REQUIRES_NEW` unique-constraint isolation in `IngestionService`, `dedupKey` on findings, `suppressionKey` on alerts | `ConcurrentIngestionTest`, `AdversarialAndEvaluationIntegrationTest` |
