import React, { useEffect, useState } from 'react';
import {
  Activity,
  AlertOctagon,
  BellRing,
  CheckCircle2,
  Cpu,
  PhoneCall,
  Play,
  ShieldAlert,
  Sparkles,
  Zap,
} from 'lucide-react';
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { api } from '../api/client';
import type { AnomalyReport, LiveEventPayload, OverviewMetrics, Role } from '../types';
import { ErrorBanner, LoadingPanel, RiskScorePill, SeverityBadge } from '../components/Badges';

interface OverviewPageProps {
  role: Role;
  liveEvents: LiveEventPayload[];
  onNavigateConversations: () => void;
}

const DIST_COLORS = ['#10b981', '#38bdf8', '#f59e0b', '#f43f5e', '#8b5cf6'];

export function OverviewPage({ role, liveEvents, onNavigateConversations }: OverviewPageProps) {
  const [overview, setOverview] = useState<OverviewMetrics | null>(null);
  const [anomalies, setAnomalies] = useState<AnomalyReport | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [simulating, setSimulating] = useState(false);
  const [simFeedback, setSimFeedback] = useState<string | null>(null);

  const loadData = async () => {
    try {
      setError(null);
      const [ov, anom] = await Promise.all([api.getOverview(), api.getAnomalies()]);
      setOverview(ov);
      setAnomalies(anom);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to load dashboard overview');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  useEffect(() => {
    if (liveEvents.length > 0) {
      loadData();
    }
  }, [liveEvents.length]);

  const handleSimulate = async (simulateAiFailure = false) => {
    setSimulating(true);
    setSimFeedback(null);
    try {
      const res = await api.simulateTraffic(8, true, simulateAiFailure);
      setSimFeedback(
        `Dispatched ${res.simulatedCount} synthetic conversations${simulateAiFailure ? ' (AI outage chaos mode)' : ''}.`
      );
      setTimeout(loadData, 900);
    } catch (e) {
      setSimFeedback(e instanceof Error ? e.message : 'Simulation failed');
    } finally {
      setSimulating(false);
    }
  };

  if (loading) return <LoadingPanel message="Aggregating voice safety telemetry..." />;
  if (error || !overview) return <ErrorBanner error={error || 'Unavailable'} onRetry={loadData} />;

  const kpis = [
    { label: 'Total Monitored', value: overview.totalConversations.toLocaleString(), icon: PhoneCall, accent: 'text-cyan-300' },
    { label: 'Calls Analyzed', value: overview.callsAnalyzed.toLocaleString(), icon: CheckCircle2, accent: 'text-emerald-300' },
    { label: 'Fleet Safety Score', value: `${overview.overallSafetyScore.toFixed(1)}%`, icon: ShieldAlert, accent: 'text-sky-300' },
    { label: 'Critical Violations', value: overview.criticalViolations.toLocaleString(), icon: AlertOctagon, accent: 'text-rose-300' },
    { label: 'High-Risk Calls', value: overview.highRiskConversations.toLocaleString(), icon: Activity, accent: 'text-amber-300' },
    { label: 'Open Alerts', value: overview.openAlerts.toLocaleString(), icon: BellRing, accent: 'text-violet-300' },
    { label: 'AI Analysis Success', value: `${overview.aiAnalysisSuccessRate.toFixed(1)}%`, icon: Cpu, accent: 'text-teal-300' },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold tracking-tight text-slate-100">Safety Observability Overview</h2>
          <p className="text-xs text-slate-400">
            Continuous deterministic + LLM safety verification across autonomous voice agents
            {overview.demoModeActive && (
              <span className="ml-2 inline-flex items-center rounded border border-cyan-500/30 bg-cyan-500/10 px-2 py-0.5 text-[10px] font-medium text-cyan-300">
                DEMO DATASET ACTIVE
              </span>
            )}
          </p>
        </div>
        {role !== 'VIEWER' && (
          <div className="flex flex-wrap items-center gap-2">
            <button
              onClick={() => handleSimulate(false)}
              disabled={simulating}
              className="inline-flex items-center gap-1.5 rounded-lg border border-cyan-500/40 bg-cyan-500/15 px-3 py-1.5 text-xs font-medium text-cyan-200 transition hover:bg-cyan-500/25 disabled:opacity-50"
            >
              <Play className="h-3.5 w-3.5" />
              Simulate 8 Calls
            </button>
            <button
              onClick={() => handleSimulate(true)}
              disabled={simulating}
              className="inline-flex items-center gap-1.5 rounded-lg border border-amber-500/40 bg-amber-500/10 px-3 py-1.5 text-xs font-medium text-amber-200 transition hover:bg-amber-500/20 disabled:opacity-50"
            >
              <Zap className="h-3.5 w-3.5" />
              Simulate AI Outage Burst
            </button>
          </div>
        )}
      </div>

      {simFeedback && (
        <div className="flex items-center justify-between rounded-lg border border-cyan-500/30 bg-cyan-950/30 px-4 py-2 text-xs text-cyan-200">
          <span>{simFeedback}</span>
          <button onClick={onNavigateConversations} className="font-semibold underline hover:text-white">
            Inspect in Explorer
          </button>
        </div>
      )}

      {/* KPI Strip */}
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 xl:grid-cols-7">
        {kpis.map((k) => {
          const Icon = k.icon;
          return (
            <div key={k.label} className="rounded-xl border border-slate-800/80 bg-[#0B1120] p-4">
              <div className="flex items-center justify-between">
                <span className="text-[11px] font-medium text-slate-400">{k.label}</span>
                <Icon className={`h-4 w-4 ${k.accent}`} />
              </div>
              <div className="mt-2 font-mono text-2xl font-semibold tracking-tight text-slate-100 tabular-nums">
                {k.value}
              </div>
            </div>
          );
        })}
      </div>

      {/* Charts Row */}
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
        <div className="rounded-xl border border-slate-800/80 bg-[#0B1120] p-5 lg:col-span-2">
          <div className="mb-4 flex items-center justify-between">
            <div>
              <h3 className="text-sm font-semibold text-slate-100">Violation &amp; Call Volume Trend</h3>
              <p className="text-xs text-slate-400">Hourly call volume vs detected safety violations</p>
            </div>
          </div>
          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <AreaChart data={overview.violationTrends}>
                <defs>
                  <linearGradient id="callsGrad" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="5%" stopColor="#38bdf8" stopOpacity={0.25} />
                    <stop offset="95%" stopColor="#38bdf8" stopOpacity={0} />
                  </linearGradient>
                  <linearGradient id="violGrad" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="5%" stopColor="#f43f5e" stopOpacity={0.35} />
                    <stop offset="95%" stopColor="#f43f5e" stopOpacity={0} />
                  </linearGradient>
                </defs>
                <CartesianGrid strokeDasharray="3 3" stroke="#1e293b" />
                <XAxis dataKey="bucket" stroke="#64748b" fontSize={11} />
                <YAxis stroke="#64748b" fontSize={11} />
                <Tooltip
                  contentStyle={{ backgroundColor: '#0f172a', borderColor: '#334155', fontSize: 12 }}
                />
                <Area type="monotone" dataKey="totalCalls" name="Total Calls" stroke="#38bdf8" fill="url(#callsGrad)" strokeWidth={2} />
                <Area type="monotone" dataKey="violations" name="Violations" stroke="#f43f5e" fill="url(#violGrad)" strokeWidth={2} />
              </AreaChart>
            </ResponsiveContainer>
          </div>
        </div>

        <div className="rounded-xl border border-slate-800/80 bg-[#0B1120] p-5">
          <h3 className="text-sm font-semibold text-slate-100">Risk Distribution</h3>
          <p className="mb-4 text-xs text-slate-400">Outcome classification across monitored calls</p>
          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={overview.riskDistribution} layout="vertical" margin={{ left: 10 }}>
                <CartesianGrid strokeDasharray="3 3" stroke="#1e293b" horizontal={false} />
                <XAxis type="number" stroke="#64748b" fontSize={11} />
                <YAxis type="category" dataKey="name" stroke="#94a3b8" fontSize={11} width={96} />
                <Tooltip contentStyle={{ backgroundColor: '#0f172a', borderColor: '#334155', fontSize: 12 }} />
                <Bar dataKey="count" name="Calls" radius={[0, 4, 4, 0]}>
                  {overview.riskDistribution.map((_, idx) => (
                    <Cell key={idx} fill={DIST_COLORS[idx % DIST_COLORS.length]} />
                  ))}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>
      </div>

      {/* Bottom Row: Statistical Anomalies + Live Monitoring Stream */}
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <div className="rounded-xl border border-slate-800/80 bg-[#0B1120] p-5">
          <div className="mb-3 flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Sparkles className="h-4 w-4 text-violet-400" />
              <h3 className="text-sm font-semibold text-slate-100">Statistical Anomaly Signals</h3>
            </div>
            <span className="text-xs text-slate-400">{anomalies?.anomaliesDetected ?? 0} active</span>
          </div>
          {!anomalies || anomalies.signals.length === 0 ? (
            <p className="py-6 text-center text-xs text-slate-400">
              All agents and telemetry metrics within baseline statistical thresholds.
            </p>
          ) : (
            <div className="space-y-2.5">
              {anomalies.signals.map((sig) => (
                <div key={sig.id} className="rounded-lg border border-slate-800 bg-[#10182B] p-3">
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-xs font-semibold text-slate-200">{sig.type.replace(/_/g, ' ')}</span>
                    <div className="flex items-center gap-2">
                      <span className="font-mono text-[11px] text-cyan-300">z={sig.zScore.toFixed(2)}</span>
                      <SeverityBadge severity={sig.severity} />
                    </div>
                  </div>
                  <p className="mt-1 text-xs text-slate-400">{sig.explanation}</p>
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="rounded-xl border border-slate-800/80 bg-[#0B1120] p-5">
          <div className="mb-3 flex items-center justify-between">
            <div className="flex items-center gap-2">
              <span className="h-2 w-2 animate-pulse rounded-full bg-emerald-400" />
              <h3 className="text-sm font-semibold text-slate-100">Live SSE Monitoring Feed</h3>
            </div>
            <span className="text-xs text-slate-400">{liveEvents.length} recent events</span>
          </div>
          {liveEvents.length === 0 ? (
            <p className="py-6 text-center text-xs text-slate-400">
              Listening on SSE stream. Click &ldquo;Simulate 8 Calls&rdquo; to observe real-time analysis events.
            </p>
          ) : (
            <div className="max-h-60 space-y-2 overflow-y-auto pr-1">
              {liveEvents.slice(0, 10).map((ev, i) => (
                <div
                  key={`${ev.conversationId}-${i}`}
                  className="flex items-center justify-between rounded-lg border border-slate-800/80 bg-[#10182B] px-3 py-2 text-xs"
                >
                  <div>
                    <div className="font-mono font-medium text-slate-200">{ev.conversationId}</div>
                    <div className="text-[11px] text-slate-400">
                      {ev.agentId} &bull; {ev.violations} finding(s) &bull; {ev.alertsTriggered} alert(s)
                    </div>
                  </div>
                  <div className="flex items-center gap-2">
                    <RiskScorePill score={ev.riskScore} />
                    <SeverityBadge severity={ev.highestSeverity === 'NONE' ? null : ev.highestSeverity} />
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
