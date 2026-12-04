# VoxGuard AI — Engineering Assessment Submission

- **Full Name**: Rashi Verma
- **Institution**: Vellore Institute of Technology
- **Roll Number**: 23BCE10005
- **GitHub URL**: https://github.com/RashiVerma14/VoxGuard-AI
- **Problem Number & Title**: Problem Statement 4 — AI Voice Agent Safety & Invariant Verification
- **Commit SHA**: `5f253488dbaaab23463fcc4407c694664a9aa531` *(core platform release; latest `HEAD` via `git rev-parse HEAD`)*

---

## 1. Problem Definition
Autonomous voice agents in financial services risk leaking PII/PCI credentials, making unauthorized return guarantees, giving fraudulent advice, or succumbing to prompt-injection attacks. Auditing 100,000 daily calls requires sub-second ingestion, deterministic compliance guarantees that hold even when external LLMs fail, verifiable invariants, and full investigation auditability.

## 2. Solution Approach with Use Case
VoxGuard AI implements a hybrid safety-monitoring platform combining a deterministic rule engine with an LLM semantic analyzer (`OpenAiCompatibleAiProvider` for Groq/OpenAI or zero-key `MockAiProvider`). Example fintech use case: a voice agent tells a wealth customer *"Guaranteed return of 14% with zero risk, confirm your SSN 123-45-6789."* Ingestion immediately acknowledges (`202 Accepted`), the orchestrator detects `POL-GUAR-002` and `POL-PRIV-001` violations, grounds verbatim quotes, scores risk (`99.78`), creates deduplicated critical alerts, persists an immutable audit trace, verifies all ten invariants, and streams the event to the analyst console.

## 3. User Interface Design
The React + TypeScript + Tailwind dark enterprise console provides eight operational views connected to backend APIs and live Server-Sent Events (SSE): Overview Dashboard, Conversation Explorer (highlighted transcripts and confidence/evidence cards), Safety Intelligence (with Precision/Recall/F1 evaluation runner), Policy Management (`ADMIN`-guarded versioned rules), Alert Center (assign/acknowledge/escalate/resolve with audit trail), Agent Performance, Audit Explorer, and System Health (live probes and invariant compliance).

## 4. System Architecture and Technical Approach
VoxGuard AI is a Java 21 / Spring Boot 3.5.3 modular monolith (`ingestion`, `conversation`, `analysis`, `ai`, `policy`, `invariant`, `risk`, `anomaly`, `alert`, `audit`, `dashboard`, `security`) backed by PostgreSQL, Redis, and Apache Kafka KRaft (with zero-infra `local` profile fallbacks). Ingestion decouples HTTP acceptance from async analysis. `DeterministicRuleEngine` evaluates versioned policies (`PolicyEntity` + `PolicyVersionEntity`), `AiResponseParser` rejects invalid JSON and penalizes ungrounded quotes, `RiskScoringService` computes bounded `[0,100]` scores using weights (`CRITICAL=100, HIGH=75, MEDIUM=45, LOW=20`) and diminishing-returns aggregation, and `AnomalyDetectionService` flags rolling z-score outliers.

## 5. Invariants, Concurrency and Edge Conditions
Ten invariants (`INV-01` to `INV-10`) are enforced in `InvariantVerificationService`, security filters, and database unique constraints: every call yields an audit record (`INV-01`); critical findings generate non-discardable alerts (`INV-02`, `INV-03`); reprocessing never duplicates findings via SHA-256 `dedupKey` (`INV-04`, `INV-10`); unresolved critical violations block `SAFE_NO_VIOLATIONS` (`INV-05`); findings bind to `conversationId` and `policyVersion` (`INV-06`); AI outages still execute deterministic rules (`INV-07`) and map to `ANALYSIS_INCOMPLETE` (`INV-09`); `VIEWER` roles receive PII-masked transcripts only (`INV-08`). Concurrent duplicate submissions use `PROPAGATION_REQUIRES_NEW` isolation to avoid Hibernate rollback taint, and out-of-order events reconstruct turns by `(sequenceNumber, eventTimestamp)`.

## 6. Empirical Benchmarks and Performance Metrics
Executed locally against the packaged Spring Boot 3.5.3 JAR (`local` profile, H2 + in-memory async bus + `MockAiProvider`) via `loadtest/run_benchmark.py`:
- **Normal (200 req, 10 threads)**: `126.72 RPS`, `0%` errors, `P50=44.17ms`, `P95=187.71ms`, `P99=283.04ms`.
- **Burst (400 req, 32 threads)**: `287.11 RPS`, `0%` errors, `P50=63.68ms`, `P95=122.17ms`, `P99=147.60ms`.
- **Duplicate storm (100 req, 16 threads)**: `161.75 RPS`, `99/100` deduplicated, `P95=65.44ms`.
- **AI Outage (100 req, `simulateAiFailure=true`)**: `121.49 RPS`, `0%` errors; `801/801` unique calls completed (`0` backlog, `0` DLT, `100%` invariant compliance).
- **Labeled Evaluation (18 scenarios)** & **JUnit Suite**: `17/17` tests passed; `Precision=1.0000`, `Recall=1.0000`, `F1=1.0000`, `FPR=0.0000`.
*(Note: Docker Compose multi-container and k6 runs require Docker and k6 installed on the host.)*

## 7. Trade-Off Analysis and Scalability Limits
A modular monolith with Kafka avoids premature microservice network overhead while preserving extraction boundaries. Using H2/in-memory fallbacks enables zero-infra demos but limits durability compared to the `docker` profile (PostgreSQL, Redis, Kafka). At 100,000 calls/day (~1.16 RPS avg, ~2.78 RPS 8h peak), ingestion leaves >100x headroom on one node; scaling beyond single-node limits partitions Kafka by `conversationId`, adds stateless workers, and shifts historical audit rows to PostgreSQL read replicas/partitions. External LLM calls remain the primary latency bottleneck, mitigated via 8s timeouts and a 5-failure circuit breaker.

## 8. AI Assistance Audit Log
An agentic coding assistant scaffolded modules, UI views, and tests. Verification caught five real issues fixed in-repo: (1) concurrent `DataIntegrityViolationException` marking outer JPA transactions rollback-only (fixed via `REQUIRES_NEW` isolation); (2) H2 lock contention on nested `REQUIRES_NEW` inside orchestration; (3) three false positives on negated disclaimers/OTP warnings (`Precision` improved from `0.7692` to `1.0000`); (4) missing `vite-env.d.ts` typing; (5) Mockito agent named-pipe issue in Windows sandbox (`mock-maker-subclass`).
