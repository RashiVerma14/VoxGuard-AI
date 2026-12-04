# VoxGuard AI — Autonomous Voice Agent Safety & Invariant Verification Platform

**VoxGuard AI** is a production-inspired fintech observability and governance platform that continuously audits autonomous voice agents at scale (100,000+ calls/day capacity model) against regulatory, privacy, adversarial prompt-injection, and policy-violation risks.

It pairs a **deterministic rule engine** and **versioned policy engine** with an **LLM provider abstraction** (supporting Groq / OpenAI-compatible endpoints or a zero-key `MockAiProvider`), gated by a **runtime Invariant Verification Engine** (`INV-01` through `INV-10`), confidence-weighted risk scoring, statistical anomaly detection, incident alerting, and a dark enterprise React + TypeScript observability console.

---

## Architecture

```mermaid
flowchart LR
    VG["Voice Gateway"] -->|REST Single/Batch/Events| API["Spring Boot 3.5 Ingestion\nJWT + Rate Limit + Idempotency"]
    API --> DB[("PostgreSQL / H2")]
    API --> REDIS[("Redis Rate Limiter")]
    API --> KAFKA["Apache Kafka / Async Executor"]
    KAFKA --> ORCH["Safety Analysis Orchestrator"]
    ORCH --> RULES["Deterministic Rule Engine"]
    ORCH --> AI["AI Provider Router\n(OpenAI-Compat / Mock)"]
    RULES --> RISK["Risk Scoring (0-100)"]
    AI --> RISK
    RISK --> INV["Invariant Verifier (INV-01..10)"]
    INV --> ALERTS["Alert & Escalation Center"]
    INV --> AUDIT["Immutable Audit Trail"]
    INV --> SSE["SSE Stream -> React UI"]
```

Detailed diagrams (high-level, conversation sequence, AI analysis & anti-hallucination, alert escalation, and failure/retry/DLT) are in [docs/architecture.md](docs/architecture.md).

---

## Technology Stack

- **Backend**: Java 21, Spring Boot 3.5.3, Spring Web, Spring Data JPA, Spring Security (JWT + RBAC), Spring Validation, Spring Actuator, Prometheus Micrometer, Springdoc OpenAPI, PostgreSQL, Redis, Apache Kafka, H2 (zero-infra local/test mode).
- **AI Safety**: `AiSafetyProvider` abstraction (`OpenAiCompatibleAiProvider` for Groq/OpenAI + zero-key `MockAiProvider`), strict JSON schema parser (`AiResponseParser`), transcript-evidence grounding, circuit breaker, and independent `DeterministicRuleEngine`.
- **Frontend**: React 18, TypeScript, Vite, Tailwind CSS, Recharts, Lucide Icons, Server-Sent Events (SSE).
- **Quality & Load Testing**: JUnit 5, MockMvc, k6 (`loadtest/k6/voxguard-loadtest.js`), Python concurrent HTTP benchmark (`loadtest/run_benchmark.py`).

---

## Prerequisites

- **Option A (Docker Compose — full Postgres + Redis + Kafka stack)**: Docker & Docker Compose.
- **Option B (Local Zero-Infra Mode)**: Java 21+, Node.js 18+. Uses embedded H2 (PostgreSQL mode), in-memory async worker pool, in-memory rate limiter, and `MockAiProvider` with **no external API key required**.

---

## Configuration

Copy `.env.example` to `.env` if customizing environment variables:

```bash
cp .env.example .env
```

Key AI provider variables (optional; defaults to `mock` mode):
- `VOXGUARD_AI_PROVIDER`: `mock` (default) or `openai-compatible`
- `VOXGUARD_AI_BASE_URL`: e.g. `https://api.groq.com/openai/v1`
- `VOXGUARD_AI_API_KEY`: API key (never logged or committed)
- `VOXGUARD_AI_MODEL`: e.g. `llama-3.3-70b-versatile`

---

## One-Command Startup (Docker)

```bash
docker compose up --build
```

- **Frontend Dashboard**: `http://localhost:3000`
- **Backend API & Swagger**: `http://localhost:8080/swagger-ui.html`
- **Actuator Health**: `http://localhost:8080/actuator/health`

## Local Zero-Infra Startup (No Docker or API Key Required)

```bash
# Terminal 1 — Backend (starts on http://localhost:8080 with 110 seeded demo calls)
cd backend
./mvnw spring-boot:run   # On Windows: .\mvnw.cmd spring-boot:run

# Terminal 2 — Frontend (starts on http://localhost:5173)
cd frontend
npm install
npm run dev
```

---

## Demo Walkthrough & Credentials

The platform seeds 3 RBAC demo accounts and 110 synthetic fintech voice-agent conversations on startup:

| Role | Username | Password | Capabilities |
|---|---|---|---|
| `ADMIN` | `admin` | `Admin@VoxGuard2026!` | Full governance, policy creation/versioning, alerts, unmasked transcripts |
| `ANALYST` | `analyst` | `Analyst@VoxGuard2026!` | Ingestion, simulation, evaluation, alert triage, unmasked transcripts |
| `VIEWER` | `viewer` | `Viewer@VoxGuard2026!` | Read-only dashboards; restricted to PII-masked transcripts |

Follow [docs/demo-guide.md](docs/demo-guide.md) for the complete 8-step live demonstration.

---

## Testing & Verification

```bash
# Run all 17 backend unit, invariant, adversarial, security, evaluation, and concurrency tests
cd backend
./mvnw test   # Windows: .\mvnw.cmd test

# Build frontend production bundle
cd frontend
npm run build
```

---

## Performance & Load Testing

```bash
# With k6 installed:
k6 run loadtest/k6/voxguard-loadtest.js

# Or with Python 3 against running backend:
python loadtest/run_benchmark.py --base-url http://localhost:8080 --out loadtest/results/benchmark-report.json
```

See [docs/performance.md](docs/performance.md) and [docs/benchmark-results.md](docs/benchmark-results.md) for the 100,000 calls/day capacity model and actual measured latency/throughput results.

---

## Documentation Index

- [Architecture & Sequence Diagrams](docs/architecture.md)
- [API Documentation](docs/api-documentation.md)
- [Safety Invariants](docs/invariants.md)
- [Security & PII Masking](docs/security.md)
- [Performance & Capacity Model](docs/performance.md)
- [Benchmark & Evaluation Results](docs/benchmark-results.md)
- [Demo Walkthrough Guide](docs/demo-guide.md)
- [AI Assistance Audit Log](docs/ai-assistance-audit.md)
- [Assessment Submission Summary](SUBMISSION.md)
