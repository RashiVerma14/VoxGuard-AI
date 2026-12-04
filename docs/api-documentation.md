# VoxGuard AI — REST & Streaming API Documentation

Base URL: `http://localhost:8080/api/v1`  
Interactive Swagger UI: `http://localhost:8080/swagger-ui.html`  
Authentication: Bearer JWT (`Authorization: Bearer <token>`) obtained from `POST /api/v1/auth/login`.

## 1. Authentication

- `POST /api/v1/auth/login` — Authenticates `username` and `password`, returns JWT (`expiresInMs`) and `UserProfile` (`ADMIN`, `ANALYST`, `VIEWER`).
- `GET /api/v1/auth/me` — Returns current authenticated user profile.

Demo Accounts (seeded by `UserSeeder`):
- `admin` / `Admin@VoxGuard2026!` (`ADMIN`)
- `analyst` / `Analyst@VoxGuard2026!` (`ANALYST`)
- `viewer` / `Viewer@VoxGuard2026!` (`VIEWER`)

## 2. Conversation Ingestion (`ADMIN`, `ANALYST`)

- `POST /api/v1/ingestion/conversations`
  - Accepts single conversation (`conversationId`, `agentId`, `customerId`, `timestamp`, `channel`, `transcript`, optional `conversationEvents`, `agentResponses`, `metadata`, `sentiment`, `durationSeconds`, `idempotencyKey`).
  - Supports `Idempotency-Key` header and `?simulateAiFailure=true|false`.
  - Returns `202 Accepted` for new ingestion, `200 OK` with `duplicate: true` for idempotent replays.
- `POST /api/v1/ingestion/conversations/batch`
  - Accepts `{ "conversations": [...] }` up to 250 items per request (`202 Accepted`).
- `POST /api/v1/ingestion/events`
  - Accepts incremental conversation events (`eventId`, `conversationId`, `agentId`, `eventType`, `sequenceNumber`, `eventTimestamp`, `speaker`, `utterance`).
  - Deduplicates by `eventId` and reconstructs out-of-order turns deterministically using `(sequenceNumber, eventTimestamp)`. Triggers safety analysis on `CALL_ENDED` / `TRANSCRIPT_FINALIZED`.
- `POST /api/v1/ingestion/simulate`
  - Body: `{ "count": 8, "includeAdversarial": true, "simulateAiFailure": false }`. Generates synthetic traffic into the live pipeline.

## 3. Conversations & Agent Analytics (`ADMIN`, `ANALYST`, `VIEWER`)

- `GET /api/v1/conversations?agentId=&severity=&outcome=&fromTime=&toTime=&search=&page=0&size=20`
- `GET /api/v1/conversations/{conversationId}` — Returns full detail; automatically masks PII in transcripts and evidence when caller has `ROLE_VIEWER`.
- `GET /api/v1/conversations/{conversationId}/restricted` — Unmasked restricted transcript (`ADMIN` / `ANALYST` only; `403 Forbidden` for `VIEWER`).
- `POST /api/v1/conversations/{conversationId}/reanalyze?simulateAiFailure=false` — Re-runs safety analysis (`ADMIN` / `ANALYST`).
- `GET /api/v1/conversations/agents/metrics` — Aggregated call count, average risk score, safety score, total violations, and critical violations per agent.

## 4. Policy Management

- `GET /api/v1/policies` — Lists all policies (`ADMIN`, `ANALYST`, `VIEWER`).
- `GET /api/v1/policies/{policyCode}/versions` — Immutable policy version history.
- `POST /api/v1/policies` — Create policy (`ADMIN` only).
- `PUT /api/v1/policies/{policyCode}` — Update policy and increment version (`ADMIN` only).
- `PATCH /api/v1/policies/{policyCode}/status` — Enable/disable policy and record new version (`ADMIN` only).

## 5. Alert Center

- `GET /api/v1/alerts?status=&severity=&search=&page=0&size=20`
- `GET /api/v1/alerts/{id}` — Alert detail + immutable `AlertHistoryEntity` timeline.
- `POST /api/v1/alerts/{id}/assign` (`ADMIN`, `ANALYST`)
- `POST /api/v1/alerts/{id}/acknowledge` (`ADMIN`, `ANALYST`)
- `POST /api/v1/alerts/{id}/escalate` (`ADMIN`, `ANALYST`)
- `POST /api/v1/alerts/{id}/resolve` (`ADMIN`, `ANALYST`) — Resolves alert and updates `unresolvedCriticalCount`.
- `POST /api/v1/alerts/{id}/notes` (`ADMIN`, `ANALYST`)

## 6. Governance, Anomalies, Audit, Evaluation & Telemetry

- `GET /api/v1/invariants/status` — Platform-wide invariant compliance summary (`INV-01` .. `INV-10`).
- `GET /api/v1/invariants/verify/{conversationId}` — On-demand invariant verification report for a conversation.
- `GET /api/v1/anomalies` — Rolling statistical anomaly report (`z`-score outliers, safety degradation, privacy spikes, AI failure spikes).
- `GET /api/v1/audit?search=&aiSuccess=&page=0&size=20` — Paginated audit execution records.
- `GET /api/v1/audit/conversation/{conversationId}` — All audit traces for a conversation.
- `GET /api/v1/dashboard/overview` — Overview KPIs, hourly trends, risk distribution, category breakdown.
- `GET /api/v1/system/health` — Live Database, Redis, Kafka/InMemory, AI Provider, queue backlog, DLT, and throughput telemetry.
- `POST /api/v1/evaluation/run` — Runs the labeled synthetic evaluation suite and returns Precision, Recall, F1, and False Positive Rate (`ADMIN`, `ANALYST`).
- `GET /api/v1/stream/events?token=<jwt>` — Server-Sent Events (SSE) stream emitting `conversation_analyzed` events in real time.
