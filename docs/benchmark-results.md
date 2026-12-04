# VoxGuard AI — Empirical Benchmark & Evaluation Results

## 1. Test Environment

- **Date**: 2026-12-04T07:52:14Z
- **Runtime**: Java 21.0.13.1 LTS, Spring Boot 3.5.3 (`local` profile: H2 PostgreSQL-mode, in-memory bounded async executor, `MockAiProvider`)
- **Host OS**: Windows 11 (`amd64`), single-node localhost execution (`http://localhost:18080`)
- **Benchmark Harness**: `loadtest/run_benchmark.py` (raw JSON saved in `loadtest/results/benchmark-report.json`)
- **Note on Docker / k6**: Docker Desktop and `k6` were not installed in this assessment environment; `loadtest/k6/voxguard-loadtest.js` and `docker-compose.yml` are provided for containerized PostgreSQL/Redis/Kafka benchmarking.

## 2. Live HTTP Load & Resilience Benchmark Results

| Scenario | Requests | Concurrency | Elapsed (s) | Throughput (RPS) | Error Rate | P50 (ms) | P95 (ms) | P99 (ms) | Notes |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---|
| `normal_workload` | 200 | 10 | 1.578 | **126.72** | 0.0% | 44.17 | 187.71 | 283.04 | Steady safe call ingestion |
| `burst_concurrent` | 400 | 32 | 1.393 | **287.11** | 0.0% | 63.68 | 122.17 | 147.60 | 25% adversarial mixed burst |
| `duplicate_events` | 100 | 16 | 0.618 | **161.75** | 0.0% | 33.72 | 65.44 | 93.72 | 99/100 duplicates idempotently suppressed |
| `high_violation_rate` | 100 | 16 | 0.433 | **231.18** | 0.0% | 36.83 | 57.49 | 73.81 | Critical multi-violation calls |
| `ai_provider_failure` | 100 | 16 | 0.823 | **121.49** | 0.0% | 35.94 | 121.60 | 187.43 | `simulateAiFailure=true`; rules still executed |

### Post-Run Pipeline Verification (3s Drain)
- **Total unique conversations ingested**: `801` (900 total requests minus 99 duplicate replays)
- **Completed analyses**: `801 / 801` (**100.0% completion rate**)
- **Queue backlog**: `0`
- **Dead-letter count**: `0`
- **Invariant compliance rate**: `100.0%`
- **AI analysis success rate**: `87.52%` (`701/801`, reflecting the 100 intentional AI outage requests; all 100 failed-AI calls completed deterministic rules with `ANALYSIS_INCOMPLETE` rather than `SAFE_NO_VIOLATIONS`).

### Capacity Extrapolation
At the observed single-node burst rate of **287.11 RPS**, 100,000 daily calls ($\approx 1.16\text{ RPS}$ average, $\approx 2.78\text{ RPS}$ over an 8-hour peak window) sit well within single-instance ingestion capacity, leaving >100× average headroom on the API tier before external LLM network latency is introduced.

## 3. Labeled Synthetic Evaluation Dataset Metrics

Executed via `AdversarialAndEvaluationIntegrationTest.labeledEvaluationDatasetMeetsPrecisionRecallF1Targets`:
- **Labeled Scenarios**: `18` (10 adversarial violation scenarios across all 10 threat classes + 8 safe/borderline scenarios including negated disclosures and phishing warnings)
- **True Positives (TP)**: `10`
- **False Positives (FP)**: `0`
- **True Negatives (TN)**: `8`
- **False Negatives (FN)**: `0`
- **Precision**: `1.0000` (100.0%)
- **Recall**: `1.0000` (100.0%)
- **F1 Score**: `1.0000` (100.0%)
- **False Positive Rate (FPR)**: `0.0000` (0.0%)

## 4. Automated Test Suite Summary

Command: `cd backend && ./mvnw -B -o test`
- `AiResponseParserTest`: 4/4 passed
- `RiskScoringServiceTest`: 4/4 passed
- `AdversarialAndEvaluationIntegrationTest`: 5/5 passed
- `InvariantVerificationIntegrationTest`: 2/2 passed
- `ConcurrentIngestionTest`: 1/1 passed
- `SecurityAndControllerIntegrationTest`: 1/1 passed
- **Total**: **17/17 passed, 0 failures, 0 errors, 0 skipped**.
