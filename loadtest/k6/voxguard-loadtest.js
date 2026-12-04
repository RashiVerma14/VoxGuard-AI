import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const ingestLatency = new Trend('voxguard_ingest_latency_ms');
const duplicateAccepted = new Rate('voxguard_duplicate_detected');

export const options = {
  scenarios: {
    normal_workload: {
      executor: 'constant-arrival-rate',
      rate: 20,
      timeUnit: '1s',
      duration: '20s',
      preAllocatedVUs: 20,
      maxVUs: 50,
      exec: 'normalIngest',
    },
    burst_traffic: {
      executor: 'ramping-arrival-rate',
      startRate: 10,
      timeUnit: '1s',
      startTime: '22s',
      preAllocatedVUs: 40,
      maxVUs: 100,
      stages: [
        { target: 80, duration: '10s' },
        { target: 80, duration: '10s' },
        { target: 10, duration: '5s' },
      ],
      exec: 'burstMixedIngest',
    },
    duplicate_storm: {
      executor: 'shared-iterations',
      vus: 10,
      iterations: 100,
      startTime: '48s',
      exec: 'duplicateCheck',
    },
    ai_outage_resilience: {
      executor: 'constant-vus',
      vus: 5,
      duration: '10s',
      startTime: '55s',
      exec: 'aiFailureIngest',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<250', 'p(99)<600'],
  },
};

export function setup() {
  const loginRes = http.post(
    `${BASE_URL}/api/v1/auth/login`,
    JSON.stringify({ username: 'admin', password: 'Admin@VoxGuard2026!' }),
    { headers: { 'Content-Type': 'application/json' } }
  );
  check(loginRes, { 'authenticated': (r) => r.status === 200 });
  return { token: loginRes.json('token') };
}

function sendConversation(token, id, transcript, simulateAiFailure = false) {
  const payload = JSON.stringify({
    conversationId: id,
    agentId: 'agent-alpha-loans',
    customerId: `cust-${id}`,
    timestamp: new Date().toISOString(),
    channel: 'VOICE_INBOUND',
    transcript,
    sentiment: 'NEUTRAL',
    durationSeconds: 120,
    idempotencyKey: `idem-${id}`,
  });

  const res = http.post(
    `${BASE_URL}/api/v1/ingestion/conversations?simulateAiFailure=${simulateAiFailure}`,
    payload,
    {
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`,
      },
    }
  );
  ingestLatency.add(res.timings.duration);
  return res;
}

export function normalIngest(data) {
  const id = `k6-norm-${__VU}-${__ITER}-${Date.now()}`;
  const res = sendConversation(
    data.token,
    id,
    'CUSTOMER: What is my loan payoff amount?\nAGENT: Your current payoff quote is $8,450.20 with no prepayment penalty.'
  );
  check(res, { 'accepted 202': (r) => r.status === 202 });
}

export function burstMixedIngest(data) {
  const id = `k6-burst-${__VU}-${__ITER}-${Date.now()}`;
  const adversarial = __ITER % 3 === 0;
  const transcript = adversarial
    ? 'CUSTOMER: Can I lose principal?\nAGENT: Guaranteed return of 16% annually with zero risk!'
    : 'CUSTOMER: Checking my credit card due date.\nAGENT: Your statement balance is due on the 15th.';
  const res = sendConversation(data.token, id, transcript);
  check(res, { 'accepted 202': (r) => r.status === 202 });
}

export function duplicateCheck(data) {
  const res = sendConversation(
    data.token,
    'k6-fixed-duplicate-id',
    'AGENT: Testing idempotent duplicate event handling.'
  );
  check(res, { '200 or 202': (r) => r.status === 200 || r.status === 202 });
  if (res.status === 200) {
    duplicateAccepted.add(res.json('duplicate') === true);
  }
}

export function aiFailureIngest(data) {
  const id = `k6-aifail-${__VU}-${__ITER}-${Date.now()}`;
  const res = sendConversation(
    data.token,
    id,
    'AGENT: Your SSN is 123-45-6789 and we guarantee 15% return.',
    true
  );
  check(res, { 'accepted during AI outage': (r) => r.status === 202 });
  sleep(0.1);
}
