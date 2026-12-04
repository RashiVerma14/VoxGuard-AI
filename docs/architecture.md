# VoxGuard AI — System Architecture

## 1. Architectural Overview

VoxGuard AI is structured as a **modular monolith** in Java 21 / Spring Boot 3.5.x with strict package boundaries (`ingestion`, `conversation`, `analysis`, `ai`, `policy`, `invariant`, `risk`, `anomaly`, `alert`, `audit`, `dashboard`, `security`) and asynchronous event-driven processing over Apache Kafka (with an in-process bounded executor fallback for zero-infrastructure local development).

Each module communicates through clean service interfaces and persisted domain entities, allowing individual modules (e.g., AI Semantic Worker, Alert Dispatcher, or Anomaly Engine) to be extracted into standalone microservices without rewriting domain logic.

## 2. High-Level System Architecture

```mermaid
flowchart LR
    VA["Voice Agents / Telephony Gateway"] -->|REST Single / Batch / Events| API["Spring Boot Ingestion API\n(JWT + Rate Limiter + Validation)"]
    API -->|Idempotency Check| DB[("PostgreSQL / H2\nConversations & Events")]
    API -->|Fast Rate Limit & Cache| REDIS[("Redis 7")]
    API -->|Publish Event| KAFKA["Apache Kafka\nvoxguard.conversations.ingest"]
    KAFKA -->|4 Concurrent Consumers| WORKER["Safety Analysis Orchestrator"]
    KAFKA -.->|Exhausted Retries| DLT["Dead Letter Topic\nvoxguard.conversations.dlt"]

    WORKER --> RULES["Deterministic Rule Engine\n(Regex + Keyword + Speaker Context)"]
    WORKER --> AI["AI Provider Router\n(Circuit Breaker + Schema Validator)"]
    AI -->|Primary| LLM["OpenAI-Compatible / Groq API"]
    AI -->|Local / Fallback| MOCK["Mock Semantic Guard"]

    RULES --> MERGE["Policy & Evidence Verifier"]
    AI --> MERGE
    MERGE --> RISK["Risk Scoring Engine\n(0-100 Confidence Weighted)"]
    RISK --> INV["Invariant Verification Engine\n(INV-01 .. INV-10)"]
    INV --> ALERT["Alerting & Escalation Engine"]
    INV --> AUDIT["Immutable Audit Trail"]
    INV --> SSE["SSE Live Telemetry Stream"]
    SSE --> UI["React + TypeScript Dashboard"]
```

## 3. Conversation Processing Sequence

```mermaid
sequenceDiagram
    autonumber
    participant Client as Voice Gateway
    participant API as IngestionController
    participant Store as IngestionService + DB
    participant Bus as Kafka / Async Bus
    participant Orch as SafetyAnalysisOrchestrator
    participant Inv as InvariantVerificationService
    participant UI as SSE Dashboard

    Client->>API: POST /api/v1/ingestion/conversations
    API->>API: JWT Auth + RateLimitFilter + @Valid
    API->>Store: Check idempotencyKey & conversationId
    alt Duplicate Key
        Store-->>Client: 200 OK (duplicate=true)
    else New Conversation
        Store->>Store: Persist Conversation (QUEUED)
        Store->>Bus: Publish ConversationAnalysisMessage
        Store-->>Client: 202 Accepted
        Bus->>Orch: Consume message (attempt=1)
        Orch->>Orch: DeterministicRuleEngine + AI + Risk + Alerts
        Orch->>Inv: verifyAndEnforce(INV-01..INV-10)
        Inv-->>Orch: VerificationReport (passed=true)
        Orch->>UI: Broadcast SSE conversation_analyzed
    end
```

## 4. AI Analysis & Anti-Hallucination Sequence

```mermaid
sequenceDiagram
    autonumber
    participant Orch as SafetyAnalysisOrchestrator
    participant Rules as DeterministicRuleEngine
    participant Router as AiProviderRouter
    participant LLM as OpenAI-Compatible / Mock
    participant Parser as AiResponseParser

    Orch->>Rules: evaluate(transcript, activePolicies)
    Rules-->>Orch: Deterministic RuleMatches (always executes)
    Orch->>Router: analyze(request)
    alt Circuit Open
        Router-->>Orch: CIRCUIT_OPEN failure
    else Circuit Closed
        Router->>LLM: POST /chat/completions (timeout=8s)
        alt Timeout / 429 / 5xx / Missing Key
            LLM-->>Router: Error
            Router-->>Orch: AI_FAILED (rule engine results preserved)
        else 200 OK
            LLM-->>Router: Structured JSON
            Router->>Parser: parseAndVerify(json, transcript)
            Parser->>Parser: Validate schema + ground evidence quotes
            Parser-->>Router: Verified candidates (ungrounded penalized)
            Router-->>Orch: AiAnalysisResult
        end
    end
```

## 5. Alert Escalation Flow

```mermaid
flowchart TD
    F["Safety Finding Persisted"] --> CHK{"Severity CRITICAL or HIGH\nor Policy Escalation?"}
    CHK -->|No| DONE["Stored on Conversation & Audit"]
    CHK -->|Yes| SUP{"Alert exists for\nconversationId:policyId:category?"}
    SUP -->|Yes| INC["Increment occurrenceCount\n(Suppress duplicate alert)"]
    SUP -->|No| CREATE["Create SafetyAlert (OPEN)\n+ Record AlertHistory CREATED"]
    CREATE --> CRIT{"Severity == CRITICAL?"}
    CRIT -->|Yes| L1["Set escalationLevel = 1"]
    CRIT -->|No| L0["escalationLevel = 0"]
    L1 --> TRIAGE["Analyst Assign / Acknowledge / Escalate"]
    L0 --> TRIAGE
    TRIAGE --> RES["Resolve Alert + Update Finding\n& unresolvedCriticalCount"]
```

## 6. Failure and Retry Flow

```mermaid
flowchart TD
    MSG["ConversationAnalysisMessage"] --> EXEC["SafetyAnalysisOrchestrator"]
    EXEC -->|AI Provider Timeout / Invalid JSON| PARTIAL["Rule Engine Still Runs\nOutcome = ANALYSIS_INCOMPLETE\n(Never SAFE_NO_VIOLATIONS)"]
    EXEC -->|DB / Unexpected Exception| RETRY{"attempt < MAX_ATTEMPTS (3)?"}
    RETRY -->|Yes| BACKOFF["Bounded Exponential Backoff\nRe-attempt with idempotent dedupKey"]
    BACKOFF --> EXEC
    RETRY -->|No| DLT["Persist DeadLetterEventEntity\nPublish to voxguard.conversations.dlt\nMark conversation DEAD_LETTERED"]
```
