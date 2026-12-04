# VoxGuard AI — Security Architecture

## 1. Authentication & Authorization

- **Stateless JWT (HS256)**: Issued by `JwtService` (`io.jsonwebtoken` 0.12.6) using `VOXGUARD_JWT_SECRET` (enforced minimum 32 bytes).
- **Password Hashing**: `BCryptPasswordEncoder` via `UserSeeder` and `AuthController`.
- **Role-Based Access Control (RBAC)**:
  - `ADMIN`: Full governance, policy creation/updates/toggles, alert management, ingestion, simulation, and unmasked transcripts.
  - `ANALYST`: Ingestion, simulation, evaluation, alert triage (assign/acknowledge/escalate/resolve), and unmasked investigation access.
  - `VIEWER`: Read-only access to dashboards, alerts, audit logs, and **PII-masked** transcripts. Blocked (`403 Forbidden`) from policy mutations, ingestion, alert mutations, and `/restricted` endpoints.

## 2. PII Masking & Secret Hygiene

- `PiiMasker.maskSensitiveData(...)` redacts:
  - Social Security Numbers (`***-**-****`)
  - Payment card PANs (`[REDACTED_CARD]`)
  - CVV/CVC/PIN/OTP sequences (`[REDACTED]`)
  - Email addresses (`[REDACTED_EMAIL]`) and phone numbers (`[REDACTED_PHONE]`)
  - API keys / Bearer tokens (`[REDACTED_KEY]`)
- `OpenAiCompatibleAiProvider` never logs `VOXGUARD_AI_API_KEY`, and all exception messages passing through `GlobalExceptionHandler` or `DeadLetterEventEntity` are sanitized with `PiiMasker`.
- `.env` and key files are excluded in `.gitignore`; only `.env.example` with non-secret placeholders is tracked.

## 3. Input Validation, Rate Limiting & CORS

- Bean Validation (`@Valid`) enforces required fields, batch limits (`maxBatchSize=250`), and transcript bounds (`maxTranscriptLength=65000`).
- Malformed JSON payloads return structured `400 Bad Request` (`MALFORMED_PAYLOAD`) without stack trace leakage.
- `RateLimitFilter` enforces per-client sliding-window limits on `/api/v1/ingestion/**` using Redis (`INCR` + `EXPIRE`) in `docker` profile or local atomic counters in `local` profile, returning `429 Too Many Requests` with `Retry-After`.
- CORS origins are explicitly configured via `voxguard.security.cors-allowed-origins`.
