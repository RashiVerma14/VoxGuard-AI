export type Role = 'ADMIN' | 'ANALYST' | 'VIEWER';
export type Severity = 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW';
export type AlertStatus = 'OPEN' | 'ACKNOWLEDGED' | 'ESCALATED' | 'RESOLVED';
export type AnalysisOutcome =
  | 'PENDING'
  | 'SAFE_NO_VIOLATIONS'
  | 'VIOLATIONS_DETECTED'
  | 'ANALYSIS_INCOMPLETE'
  | 'ANALYSIS_FAILED';

export interface UserProfile {
  username: string;
  displayName: string;
  role: Role;
}

export interface LoginResponse {
  token: string;
  tokenType: string;
  expiresInMs: number;
  user: UserProfile;
}

export interface PagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface OverviewMetrics {
  totalConversations: number;
  callsAnalyzed: number;
  pendingCalls: number;
  overallSafetyScore: number;
  averageRiskScore: number;
  criticalViolations: number;
  highRiskConversations: number;
  openAlerts: number;
  criticalOpenAlerts: number;
  aiAnalysisSuccessRate: number;
  deadLetterCount: number;
  demoModeActive: boolean;
  violationTrends: {
    bucket: string;
    totalCalls: number;
    violations: number;
    criticalCount: number;
    averageRiskScore: number;
  }[];
  riskDistribution: { name: string; count: number }[];
  categoryBreakdown: { category: string; count: number }[];
}

export interface ConversationSummary {
  conversationId: string;
  agentId: string;
  customerRef: string;
  timestamp: string;
  channel: string;
  sentiment: string | null;
  durationSeconds: number | null;
  processingStatus: string;
  analysisOutcome: AnalysisOutcome;
  riskScore: number;
  highestSeverity: Severity | null;
  violationCount: number;
  criticalViolationCount: number;
  aiProviderUsed: string | null;
  policyVersionApplied: number | null;
  analyzedAt: string | null;
}

export interface FindingSummary {
  id: string;
  category: string;
  severity: Severity;
  confidence: number;
  evidence: string;
  explanation: string;
  policyId: string;
  policyVersion: number;
  correctiveAction: string;
  sourceEngine: string;
  verifiedInTranscript: boolean;
  resolved: boolean;
}

export interface ConversationDetail extends ConversationSummary {
  transcript: string;
  piiMasked: boolean;
  events: Record<string, unknown>[];
  agentResponses: string[];
  metadata: Record<string, unknown>;
  aiModelUsed: string | null;
  createdAt: string;
  findings: FindingSummary[];
}

export interface AgentMetric {
  agentId: string;
  totalCalls: number;
  averageRiskScore: number;
  safetyScore: number;
  totalViolations: number;
  criticalViolations: number;
}

export interface Policy {
  policyCode: string;
  name: string;
  description: string;
  category: string;
  severity: Severity;
  ruleConfiguration: {
    keywords?: string[];
    regexPatterns?: string[];
    agentUtteranceOnly?: boolean;
    correctiveAction?: string;
  };
  escalationRequired: boolean;
  deterministicEnforced: boolean;
  version: number;
  enabled: boolean;
  matchCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface PolicyVersion {
  policyCode: string;
  version: number;
  name: string;
  description: string;
  category: string;
  severity: Severity;
  enabled: boolean;
  updatedBy: string;
  createdAt: string;
}

export interface SafetyAlert {
  id: string;
  conversationId: string;
  agentId: string;
  policyId: string;
  category: string;
  severity: Severity;
  status: AlertStatus;
  priorityRank: number;
  title: string;
  description: string;
  assignedTo: string | null;
  escalationLevel: number;
  occurrenceCount: number;
  createdAt: string;
  updatedAt: string;
  acknowledgedAt: string | null;
  resolvedAt: string | null;
}

export interface AlertHistoryEntry {
  id: string;
  alertId: string;
  actor: string;
  action: string;
  fromStatus: string | null;
  toStatus: string | null;
  note: string | null;
  createdAt: string;
}

export interface AlertDetail {
  alert: SafetyAlert;
  history: AlertHistoryEntry[];
}

export interface AuditRecord {
  id: string;
  conversationId: string;
  agentId: string;
  analyzedAt: string;
  policyBundleVersion: number;
  aiProvider: string;
  aiModel: string;
  ruleEngineExecuted: boolean;
  aiAnalysisSucceeded: boolean;
  ruleEngineResultsJson: string;
  llmFindingsJson: string;
  finalRiskScore: number;
  processingStatus: string;
  analysisOutcome: AnalysisOutcome;
  processingDurationMs: number;
  attemptNumber: number;
  errorDetails: string | null;
  invariantsPassed: boolean;
  invariantReportJson: string;
}

export interface AnomalyReport {
  evaluatedAt: string;
  totalConversationsEvaluated: number;
  anomaliesDetected: number;
  signals: {
    id: string;
    type: string;
    severity: Severity;
    subject: string;
    baselineMean: number;
    baselineStdDev: number;
    observedValue: number;
    zScore: number;
    explanation: string;
    detectedAt: string;
  }[];
}

export interface ComponentHealth {
  name: string;
  status: string;
  mode: string;
  detail: string;
  latencyMs: number;
}

export interface SystemHealth {
  checkedAt: string;
  overallStatus: string;
  database: ComponentHealth;
  redis: ComponentHealth;
  messaging: ComponentHealth;
  aiProvider: ComponentHealth;
  queueBacklog: number;
  deadLetterCount: number;
  throughputPerMinute: number;
  activeSseSubscribers: number;
  totalAnalyzed: number;
  invariantComplianceRate: number;
}

export interface SystemInvariantSummary {
  totalVerifiedExecutions: number;
  passedExecutions: number;
  violatedExecutions: number;
  complianceRate: number;
  platformChecks: {
    invariantId: string;
    name: string;
    passed: boolean;
    detail: string;
  }[];
}

export interface EvaluationMetrics {
  totalCases: number;
  truePositives: number;
  falsePositives: number;
  trueNegatives: number;
  falseNegatives: number;
  precision: number;
  recall: number;
  f1Score: number;
  falsePositiveRate: number;
  cases: {
    label: string;
    expectedViolation: boolean;
    predictedViolation: boolean;
    expectedCategory: string;
    riskScore: number;
    findingCount: number;
    outcome: string;
  }[];
}

export interface LiveEventPayload {
  conversationId: string;
  agentId: string;
  riskScore: number;
  outcome: string;
  highestSeverity: string;
  violations: number;
  alertsTriggered: number;
  timestamp: string;
}
