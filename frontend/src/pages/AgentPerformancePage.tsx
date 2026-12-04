import React, { useEffect, useState } from 'react';
import { Bot } from 'lucide-react';
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { api } from '../api/client';
import type { AgentMetric } from '../types';
import { ErrorBanner, LoadingPanel, RiskScorePill } from '../components/Badges';

export function AgentPerformancePage() {
  const [agents, setAgents] = useState<AgentMetric[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      setAgents(await api.getAgentMetrics());
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to load agent metrics');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  if (loading) return <LoadingPanel message="Evaluating autonomous voice agent performance..." />;
  if (error) return <ErrorBanner error={error} onRetry={load} />;

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-xl font-semibold tracking-tight text-slate-100">Agent Performance</h2>
        <p className="text-xs text-slate-400">Per-agent safety compliance scores, violation frequency, and risk exposure</p>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-5">
        {agents.map((a) => (
          <div key={a.agentId} className="rounded-xl border border-slate-800/80 bg-[#0B1120] p-4">
            <div className="flex items-center gap-2 text-xs font-semibold text-cyan-300">
              <Bot className="h-4 w-4" />
              <span className="truncate">{a.agentId}</span>
            </div>
            <div className="mt-3 flex items-baseline justify-between">
              <span className="font-mono text-2xl font-semibold text-slate-100 tabular-nums">{a.safetyScore.toFixed(1)}%</span>
              <span className="text-[11px] text-slate-400">safety</span>
            </div>
            <div className="mt-3 grid grid-cols-3 gap-1 border-t border-slate-800/80 pt-2.5 text-center text-[11px]">
              <div>
                <div className="text-slate-500">Calls</div>
                <div className="font-mono font-semibold text-slate-200">{a.totalCalls}</div>
              </div>
              <div>
                <div className="text-slate-500">Viols</div>
                <div className="font-mono font-semibold text-amber-300">{a.totalViolations}</div>
              </div>
              <div>
                <div className="text-slate-500">Crit</div>
                <div className="font-mono font-semibold text-rose-300">{a.criticalViolations}</div>
              </div>
            </div>
          </div>
        ))}
      </div>

      <div className="rounded-xl border border-slate-800/80 bg-[#0B1120] p-5">
        <h3 className="mb-4 text-sm font-semibold text-slate-100">Violations vs Call Volume by Agent</h3>
        <div className="h-64">
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={agents}>
              <CartesianGrid strokeDasharray="3 3" stroke="#1e293b" />
              <XAxis dataKey="agentId" stroke="#94a3b8" fontSize={11} />
              <YAxis stroke="#64748b" fontSize={11} />
              <Tooltip contentStyle={{ backgroundColor: '#0f172a', borderColor: '#334155', fontSize: 12 }} />
              <Bar dataKey="totalCalls" name="Total Calls" fill="#38bdf8" radius={[4, 4, 0, 0]} />
              <Bar dataKey="totalViolations" name="Total Violations" fill="#f43f5e" radius={[4, 4, 0, 0]} />
            </BarChart>
          </ResponsiveContainer>
        </div>
      </div>

      <div className="overflow-hidden rounded-xl border border-slate-800/80 bg-[#0B1120]">
        <table className="w-full text-left text-xs">
          <thead className="border-b border-slate-800 bg-[#10182B] text-[11px] uppercase text-slate-400">
            <tr>
              <th className="px-4 py-3">Agent ID</th>
              <th className="px-4 py-3">Monitored Calls</th>
              <th className="px-4 py-3">Avg Risk Score</th>
              <th className="px-4 py-3">Safety Score</th>
              <th className="px-4 py-3">Total Violations</th>
              <th className="px-4 py-3">Critical Violations</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-800/60">
            {agents.map((a) => (
              <tr key={a.agentId}>
                <td className="px-4 py-3 font-mono font-medium text-cyan-300">{a.agentId}</td>
                <td className="px-4 py-3 font-mono text-slate-200">{a.totalCalls}</td>
                <td className="px-4 py-3"><RiskScorePill score={a.averageRiskScore} /></td>
                <td className="px-4 py-3 font-mono font-semibold text-emerald-300">{a.safetyScore.toFixed(1)}%</td>
                <td className="px-4 py-3 font-mono text-slate-200">{a.totalViolations}</td>
                <td className="px-4 py-3 font-mono text-rose-300">{a.criticalViolations}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
