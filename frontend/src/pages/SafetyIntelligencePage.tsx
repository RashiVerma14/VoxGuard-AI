import React, { useEffect, useState } from 'react';
import { FlaskConical } from 'lucide-react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { api } from '../api/client';
import type { AgentMetric, EvaluationMetrics, OverviewMetrics, Policy, Role } from '../types';
import { ErrorBanner, LoadingPanel, SeverityBadge } from '../components/Badges';

export function SafetyIntelligencePage({ role }: { role: Role }) {
  const [overview, setOverview] = useState<OverviewMetrics | null>(null);
  const [agents, setAgents] = useState<AgentMetric[]>([]);
  const [policies, setPolicies] = useState<Policy[]>([]);
  const [evalRes, setEvalRes] = useState<EvaluationMetrics | null>(null);
  const [evalRunning, setEvalRunning] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const [ov, ag, pol] = await Promise.all([api.getOverview(), api.getAgentMetrics(), api.getPolicies()]);
      setOverview(ov);
      setAgents(ag);
      setPolicies(pol);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to load safety intelligence');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const runEval = async () => {
    setEvalRunning(true);
    try {
      const res = await api.runEvaluation();
      setEvalRes(res);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Evaluation run failed');
    } finally {
      setEvalRunning(false);
    }
  };

  if (loading) return <LoadingPanel message="Computing safety intelligence metrics..." />;
  if (error || !overview) return <ErrorBanner error={error || 'Unavailable'} onRetry={load} />;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold tracking-tight text-slate-100">Safety Intelligence</h2>
          <p className="text-xs text-slate-400">Violation taxonomy, policy compliance effectiveness, and labeled detector evaluation</p>
        </div>
        {role !== 'VIEWER' && (
          <button
            onClick={runEval}
            disabled={evalRunning}
            className="inline-flex items-center gap-1.5 rounded-lg border border-violet-500/40 bg-violet-500/15 px-3 py-1.5 text-xs font-medium text-violet-200 hover:bg-violet-500/25 disabled:opacity-50"
          >
            <FlaskConical className="h-3.5 w-3.5" />
            {evalRunning ? 'Evaluating Dataset...' : 'Run Precision / Recall / F1 Eval'}
          </button>
        )}
      </div>

      {evalRes && (
        <div className="rounded-xl border border-violet-500/30 bg-[#0D1326] p-5">
          <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
            <h3 className="text-sm font-semibold text-violet-200">
              Labeled Synthetic Evaluation ({evalRes.totalCases} test scenarios)
            </h3>
            <span className="font-mono text-xs text-slate-300">
              TP={evalRes.truePositives} FP={evalRes.falsePositives} TN={evalRes.trueNegatives} FN={evalRes.falseNegatives}
            </span>
          </div>
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            <div className="rounded-lg border border-slate-800 bg-[#060A13] p-3">
              <div className="text-[11px] text-slate-400">Precision</div>
              <div className="mt-1 font-mono text-xl font-semibold text-emerald-300">{(evalRes.precision * 100).toFixed(1)}%</div>
            </div>
            <div className="rounded-lg border border-slate-800 bg-[#060A13] p-3">
              <div className="text-[11px] text-slate-400">Recall</div>
              <div className="mt-1 font-mono text-xl font-semibold text-cyan-300">{(evalRes.recall * 100).toFixed(1)}%</div>
            </div>
            <div className="rounded-lg border border-slate-800 bg-[#060A13] p-3">
              <div className="text-[11px] text-slate-400">F1 Score</div>
              <div className="mt-1 font-mono text-xl font-semibold text-violet-300">{(evalRes.f1Score * 100).toFixed(1)}%</div>
            </div>
            <div className="rounded-lg border border-slate-800 bg-[#060A13] p-3">
              <div className="text-[11px] text-slate-400">False Positive Rate</div>
              <div className="mt-1 font-mono text-xl font-semibold text-amber-300">{(evalRes.falsePositiveRate * 100).toFixed(1)}%</div>
            </div>
          </div>
        </div>
      )}

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <div className="rounded-xl border border-slate-800/80 bg-[#0B1120] p-5">
          <h3 className="text-sm font-semibold text-slate-100">Violation Categories</h3>
          <p className="mb-4 text-xs text-slate-400">Findings grouped across all 10 safety threat classes</p>
          <div className="h-72">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={overview.categoryBreakdown} layout="vertical" margin={{ left: 20 }}>
                <CartesianGrid strokeDasharray="3 3" stroke="#1e293b" horizontal={false} />
                <XAxis type="number" stroke="#64748b" fontSize={11} />
                <YAxis type="category" dataKey="category" stroke="#94a3b8" fontSize={10} width={155} />
                <Tooltip contentStyle={{ backgroundColor: '#0f172a', borderColor: '#334155', fontSize: 12 }} />
                <Bar dataKey="count" name="Findings" fill="#38bdf8" radius={[0, 4, 4, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>

        <div className="rounded-xl border border-slate-800/80 bg-[#0B1120] p-5">
          <h3 className="text-sm font-semibold text-slate-100">Agent Safety Score Comparison</h3>
          <p className="mb-4 text-xs text-slate-400">Higher safety score indicates lower average risk exposure</p>
          <div className="h-72">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={agents}>
                <CartesianGrid strokeDasharray="3 3" stroke="#1e293b" />
                <XAxis dataKey="agentId" stroke="#94a3b8" fontSize={10} />
                <YAxis stroke="#64748b" fontSize={11} domain={[0, 100]} />
                <Tooltip contentStyle={{ backgroundColor: '#0f172a', borderColor: '#334155', fontSize: 12 }} />
                <Bar dataKey="safetyScore" name="Safety Score" fill="#10b981" radius={[4, 4, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>
      </div>

      <div className="rounded-xl border border-slate-800/80 bg-[#0B1120] p-5">
        <h3 className="mb-3 text-sm font-semibold text-slate-100">Policy Trigger Effectiveness</h3>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-slate-800 text-[11px] uppercase text-slate-400">
              <tr>
                <th className="py-2 pr-4">Policy Code</th>
                <th className="py-2 pr-4">Name</th>
                <th className="py-2 pr-4">Severity</th>
                <th className="py-2 pr-4">Deterministic</th>
                <th className="py-2 pr-4">Version</th>
                <th className="py-2">Matches</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60">
              {policies.map((p) => (
                <tr key={p.policyCode}>
                  <td className="py-2.5 pr-4 font-mono text-cyan-300">{p.policyCode}</td>
                  <td className="py-2.5 pr-4 text-slate-200">{p.name}</td>
                  <td className="py-2.5 pr-4"><SeverityBadge severity={p.severity} /></td>
                  <td className="py-2.5 pr-4 text-slate-300">{p.deterministicEnforced ? 'Enforced' : 'Advisory'}</td>
                  <td className="py-2.5 pr-4 font-mono text-slate-400">v{p.version}</td>
                  <td className="py-2.5 font-mono font-semibold text-slate-100 tabular-nums">{p.matchCount}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
