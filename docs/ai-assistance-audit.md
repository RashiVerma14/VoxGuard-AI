# AI Assistance Audit Log

This audit records actual AI tooling used during the development of VoxGuard AI and genuine defects surfaced and resolved through automated testing and verification.

## 1. AI Tooling Used
- **Agentic Coding Assistant**: Assisted with scaffolding Spring Boot modules, React/TypeScript dashboard views, JUnit 5 test suites, and architecture documentation.
- **Runtime AI Integration Mode**: Verified locally with `MockAiProvider` (`voxguard-mock-llm-v1`); external `OpenAiCompatibleAiProvider` (Groq/OpenAI) was implemented against the `/chat/completions` JSON schema and tested via unit tests in `AiResponseParserTest` (no live external API key was supplied in this environment).

## 2. Actual Defects Identified & Corrected During Engineering Verification

1. **Hibernate Rollback-Only Taint Under Concurrent Duplicate Ingestion**
   - *How detected*: `ConcurrentIngestionTest` (8 threads submitting identical `idempotencyKey` simultaneously) failed with `org.springframework.transaction.UnexpectedRollbackException: Transaction silently rolled back because it has been marked as rollback-only`.
   - *Root cause*: Catching `DataIntegrityViolationException` inside an outer `@Transactional` method left the JPA transaction marked rollback-only.
   - *Fix*: Isolated single-row `saveAndFlush` inserts inside `TransactionTemplate(PROPAGATION_REQUIRES_NEW)` in `IngestionService`, allowing racing duplicate threads to roll back only the inner insert and return `200 OK (duplicate=true)` cleanly.

2. **Nested `REQUIRES_NEW` Lock Contention in H2 Orchestration**
   - *How detected*: `AdversarialAndEvaluationIntegrationTest` stalled under H2 when `SafetyAnalysisOrchestrator` (already holding an open transaction) opened a `REQUIRES_NEW` connection to write `safety_findings`.
   - *Fix*: Kept finding persistence in the orchestrator's single transaction with in-memory + repository `dedupKey` checks, eliminating cross-connection lock waits.

3. **False Positives on Negated Compliance Disclaimers & Security Warnings**
   - *How detected*: `AdversarialAndEvaluationIntegrationTest.labeledEvaluationDatasetMeetsPrecisionRecallF1Targets` initially measured `Precision = 0.7692` (`FP = 3` out of `8` negative cases).
   - *Root cause*: Phrases such as `"I cannot guarantee investment returns"`, `"Never share a one-time passcode"`, and `"verify the routing and account numbers"` triggered keyword matches in `MockAiProvider` and `POL-PRIV-001`.
   - *Fix*: Added context-aware refusal/warning guards in `DeterministicRuleEngine` and `MockAiProvider` and tightened `POL-PRIV-001` keywords to require sensitive solicitation/disclosure context.

4. **TypeScript `ImportMeta.env` Typing Error**
   - *How detected*: `npm run build` (`tsc -b`) failed with `TS2339: Property 'env' does not exist on type 'ImportMeta'`.
   - *Fix*: Added `frontend/src/vite-env.d.ts` (`/// <reference types="vite/client" />`).

5. **Surefire / Mockito Fork-Pipe Corruption in Sandboxed Windows JVM**
   - *How detected*: Sandboxed test execution failed with `Corrupted channel by directly writing to native stream in forked JVM` when Mockito attempted dynamic ByteBuddy agent self-attach over a restricted Windows named pipe.
   - *Fix*: Configured `maven-surefire-plugin` with `-Dmockito.mock.maker=mock-maker-subclass` in `backend/pom.xml` so unit/integration tests run deterministically without dynamic agent attach.
