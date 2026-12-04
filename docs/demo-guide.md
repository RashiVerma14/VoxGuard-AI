# VoxGuard AI — Live Demo Walkthrough Guide

## 1. Starting the Platform (Zero External API Keys Required)

Using Docker Compose:
```bash
docker compose up --build
```
Or locally without Docker (H2 PostgreSQL-mode + in-memory async bus + Mock AI):
```bash
# Terminal 1 — Backend
cd backend && ./mvnw spring-boot:run

# Terminal 2 — Frontend
cd frontend && npm install && npm run dev
```
Open the dashboard at `http://localhost:5173` (local dev) or `http://localhost:3000` (Docker).

## 2. End-to-End 8-Step Demonstration Scenario

1. **Sign In**: Use the Quick RBAC selector for **Admin** (`admin` / `Admin@VoxGuard2026!`) or **Analyst** (`analyst` / `Analyst@VoxGuard2026!`).
2. **Observe Baseline Telemetry**: On **Overview**, view the 110 pre-seeded synthetic fintech calls, safety score, violation trends, risk distribution, and statistical anomaly signals (e.g., `agent-epsilon-fraud` risk outlier).
3. **Ingest / Simulate Live Violations**: Click **Simulate 8 Calls** (or send a `POST /api/v1/ingestion/conversations` request containing an unauthorized guarantee + SSN disclosure). Watch the **Live SSE Monitoring Feed** update immediately.
4. **Inspect Evidence in Conversation Explorer**: Open **Conversation Explorer**, click the flagged conversation, and inspect the highlighted transcript turns, policy ID & version (`POL-GUAR-002 v1`, `POL-PRIV-001 v1`), and confidence scores.
5. **Verify Policy Governance**: Open **Policy Management**, inspect deterministic lock status and immutable version history (`Versions`), or create/toggle a policy as `ADMIN`.
6. **Verify Invariants & Chaos Resilience**: In the conversation drawer, click **Test AI Failure** (or **Simulate AI Outage Burst** on Overview). Confirm deterministic rules still catch critical violations and the outcome becomes `ANALYSIS_INCOMPLETE` rather than `SAFE_NO_VIOLATIONS` (`INV-07`, `INV-09`).
7. **Triage Incident in Alert Center**: Navigate to **Alert Center**, open the critical alert, assign it to `analyst`, acknowledge, add an investigation note, and resolve it—observing the immutable audit trail.
8. **Inspect Full Audit & System Health**: Open **Audit Explorer** to view the JSON rule-engine results, LLM outputs, and invariant verification report; open **System Health** to inspect DB/Redis/Messaging/AI probes and all 10 runtime invariants.
