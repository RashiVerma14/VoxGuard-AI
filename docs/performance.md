# VoxGuard AI — Capacity Model & Performance Engineering

## 1. Target Capacity: 100,000 Calls / Day

- **Daily volume**: $100{,}000\text{ calls/day}$
- **Average sustained rate**:
  $$\frac{100{,}000}{86{,}400\text{ s}} \approx 1.16\text{ calls/sec}$$
- **Business-hour concentration assumption**: Assume 80% of call volume occurs within an 8-hour peak window ($28{,}800\text{ s}$):
  $$\frac{80{,}000}{28{,}800\text{ s}} \approx 2.78\text{ calls/sec}$$
- **Micro-burst peak factor ($10\times$ spike during market open / outage)**:
  $$\approx 28\text{ calls/sec sustained burst (target design headroom: } \ge 50\text{–}100\text{ RPS ingestion)}$$

## 2. Architectural Bottlenecks & Mitigations

1. **Decoupled Ingestion vs. Analysis**: `POST /api/v1/ingestion/conversations` persists the conversation, verifies idempotency, publishes a lightweight message to Kafka (`voxguard.conversations.ingest`, 4 partitions) or the bounded `ThreadPoolTaskExecutor` (`core=6, max=16, queue=2000`), and returns `202 Accepted` without waiting for LLM latency.
2. **Idempotent Fast-Path & Unique Indexes**: Composite and unique indexes on `conversations(conversation_id, idempotency_key)`, `conversation_events(event_id)`, `safety_findings(dedup_key)`, and `safety_alerts(suppression_key)` prevent duplicate work under retries.
3. **Connection Pooling & JDBC Batching**: HikariCP (`max=30, min=10` in Docker profile) with Hibernate `jdbc.batch_size=50` and `order_inserts=true`.
4. **LLM Resilience & Circuit Breaker**: External OpenAI-compatible calls use bounded timeouts (`8000ms`), `maxRetries=2`, and a 5-failure circuit breaker (`AiProviderRouter`). When open, deterministic rules continue executing at sub-millisecond latency without stalling worker threads.

## 3. Horizontal Scaling Path

- **API Tier**: Stateless JWT authentication allows horizontal scaling behind any L7 load balancer. Rate limiting shares state via Redis (`voxguard:ratelimit:<client>:<epochMin>`).
- **Messaging Tier**: Partition `voxguard.conversations.ingest` by `conversationId` across $N$ partitions (e.g., 16 or 32 partitions) so ordering per conversation is preserved while scaling consumer replicas horizontally.
- **Database Tier**: Read-heavy dashboard queries can route to PostgreSQL read replicas, and `audit_records` / `conversations` can be range-partitioned monthly on `analyzed_at` / `conversation_timestamp`.
