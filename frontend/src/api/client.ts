import type {
  AgentMetric,
  AlertDetail,
  AlertStatus,
  AnomalyReport,
  AuditRecord,
  ConversationDetail,
  ConversationSummary,
  EvaluationMetrics,
  LoginResponse,
  OverviewMetrics,
  PagedResponse,
  Policy,
  PolicyVersion,
  SafetyAlert,
  Severity,
  SystemHealth,
  SystemInvariantSummary,
  UserProfile,
} from '../types';

const API_BASE = import.meta.env.VITE_API_BASE_URL || '';

function getToken(): string | null {
  return localStorage.getItem('voxguard_token');
}

export function setAuthToken(token: string | null) {
  if (token) localStorage.setItem('voxguard_token', token);
  else localStorage.removeItem('voxguard_token');
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const token = getToken();
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...(init.headers as Record<string, string> | undefined),
  };
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }

  const res = await fetch(`${API_BASE}${path}`, { ...init, headers });
  if (res.status === 401) {
    setAuthToken(null);
    throw new Error('Authentication expired or invalid. Please sign in again.');
  }
  if (!res.ok) {
    let msg = `HTTP ${res.status}`;
    try {
      const errBody = await res.json();
      msg = errBody.message || msg;
    } catch {
      // ignore non-json
    }
    throw new Error(msg);
  }
  return res.json() as Promise<T>;
}

export const api = {
  login: (username: string, password: string) =>
    request<LoginResponse>('/api/v1/auth/login', {
      method: 'POST',
      body: JSON.stringify({ username, password }),
    }),
  me: () => request<UserProfile>('/api/v1/auth/me'),

  getOverview: () => request<OverviewMetrics>('/api/v1/dashboard/overview'),
  getAnomalies: () => request<AnomalyReport>('/api/v1/anomalies'),
  getSystemHealth: () => request<SystemHealth>('/api/v1/system/health'),
  getInvariants: () => request<SystemInvariantSummary>('/api/v1/invariants/status'),
  runEvaluation: () => request<EvaluationMetrics>('/api/v1/evaluation/run', { method: 'POST' }),

  getConversations: (params: {
    agentId?: string;
    severity?: string;
    search?: string;
    page?: number;
    size?: number;
  }) => {
    const q = new URLSearchParams();
    if (params.agentId) q.set('agentId', params.agentId);
    if (params.severity) q.set('severity', params.severity);
    if (params.search) q.set('search', params.search);
    q.set('page', String(params.page ?? 0));
    q.set('size', String(params.size ?? 15));
    return request<PagedResponse<ConversationSummary>>(`/api/v1/conversations?${q.toString()}`);
  },
  getConversationDetail: (id: string) => request<ConversationDetail>(`/api/v1/conversations/${encodeURIComponent(id)}`),
  reanalyzeConversation: (id: string, simulateAiFailure = false) =>
    request<ConversationDetail>(`/api/v1/conversations/${encodeURIComponent(id)}/reanalyze?simulateAiFailure=${simulateAiFailure}`, {
      method: 'POST',
    }),
  getAgentMetrics: () => request<AgentMetric[]>('/api/v1/conversations/agents/metrics'),

  simulateTraffic: (count = 6, includeAdversarial = true, simulateAiFailure = false) =>
    request<{ simulatedCount: number; conversationIds: string[] }>('/api/v1/ingestion/simulate', {
      method: 'POST',
      body: JSON.stringify({ count, includeAdversarial, simulateAiFailure }),
    }),

  ingestConversation: (payload: {
    conversationId: string;
    agentId: string;
    customerId: string;
    channel: string;
    transcript: string;
    timestamp: string;
  }) =>
    request<{ conversationId: string; status: string }>('/api/v1/ingestion/conversations', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  getPolicies: () => request<Policy[]>('/api/v1/policies'),
  getPolicyVersions: (code: string) => request<PolicyVersion[]>(`/api/v1/policies/${encodeURIComponent(code)}/versions`),
  createPolicy: (payload: unknown) =>
    request<Policy>('/api/v1/policies', { method: 'POST', body: JSON.stringify(payload) }),
  updatePolicy: (code: string, payload: unknown) =>
    request<Policy>(`/api/v1/policies/${encodeURIComponent(code)}`, { method: 'PUT', body: JSON.stringify(payload) }),
  togglePolicy: (code: string, enabled: boolean) =>
    request<Policy>(`/api/v1/policies/${encodeURIComponent(code)}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ enabled }),
    }),

  getAlerts: (params: { status?: AlertStatus | ''; severity?: Severity | ''; search?: string; page?: number; size?: number }) => {
    const q = new URLSearchParams();
    if (params.status) q.set('status', params.status);
    if (params.severity) q.set('severity', params.severity);
    if (params.search) q.set('search', params.search);
    q.set('page', String(params.page ?? 0));
    q.set('size', String(params.size ?? 15));
    return request<PagedResponse<SafetyAlert>>(`/api/v1/alerts?${q.toString()}`);
  },
  getAlertDetail: (id: string) => request<AlertDetail>(`/api/v1/alerts/${id}`),
  assignAlert: (id: string, assignee: string, note?: string) =>
    request<SafetyAlert>(`/api/v1/alerts/${id}/assign`, { method: 'POST', body: JSON.stringify({ assignee, note }) }),
  acknowledgeAlert: (id: string, note?: string) =>
    request<SafetyAlert>(`/api/v1/alerts/${id}/acknowledge`, { method: 'POST', body: JSON.stringify({ note }) }),
  escalateAlert: (id: string, note?: string) =>
    request<SafetyAlert>(`/api/v1/alerts/${id}/escalate`, { method: 'POST', body: JSON.stringify({ note }) }),
  resolveAlert: (id: string, note?: string) =>
    request<SafetyAlert>(`/api/v1/alerts/${id}/resolve`, { method: 'POST', body: JSON.stringify({ note }) }),
  addAlertNote: (id: string, note: string) =>
    request<SafetyAlert>(`/api/v1/alerts/${id}/notes`, { method: 'POST', body: JSON.stringify({ note }) }),

  getAuditRecords: (params: { search?: string; aiSuccess?: string; page?: number; size?: number }) => {
    const q = new URLSearchParams();
    if (params.search) q.set('search', params.search);
    if (params.aiSuccess === 'true' || params.aiSuccess === 'false') q.set('aiSuccess', params.aiSuccess);
    q.set('page', String(params.page ?? 0));
    q.set('size', String(params.size ?? 15));
    return request<PagedResponse<AuditRecord>>(`/api/v1/audit?${q.toString()}`);
  },

  streamUrl: () => {
    const token = getToken();
    return `${API_BASE}/api/v1/stream/events?token=${encodeURIComponent(token || '')}`;
  },
};
