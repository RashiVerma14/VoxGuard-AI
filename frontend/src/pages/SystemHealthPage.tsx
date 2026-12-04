import React, { useEffect, useState } from 'react';
import { Activity, CheckCircle2, Cpu, Database, HardDrive, RefreshCw, Server, ShieldCheck } from 'lucide-react';
import { api } from '../api/client';
import type { SystemHealth, SystemInvariantSummary } from '../types';
import { ErrorBanner, LoadingPanel } from '../components/Badges';

export function SystemHealthPage() {
  const [health, setHealth] = useState<SystemHealth | null>(null);
  const [invariants, setInvariants] = useState<SystemInvariantSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const [h, inv] = await Promise.all([api.getSystemHealth(), api.getInvariants()]);
      setHealth(h);
      setInvariants(inv);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to load system health');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  if (loading) return <LoadingPanel message="Probing infrastructure & invariant checks..." />;
  if (error || !health || !invariants) return <ErrorBanner error={error || 'Unavailable'} onRetry={load} />;

  const components = [
    { comp: health.database, icon: Database },
    { comp: health.redis, icon: HardDrive },
    { comp: health.messaging, icon: Server },
    { comp: health.aiProvider, icon: Cpu },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold tracking-tight text-slate-100">System Health &amp; Invariants</h2>
          <p className="text-xs text-slate-400">Live dependency probes, queue telemetry, and formal safety invariant enforcement</p>
        </div>
        <button
          onClick={load}
          className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-[#0B1120] px-3 py-1.5 text-xs font-medium text-slate-200 hover:bg-slate-800"
        >
          <RefreshCw className="h-3.5 w-3.5" /> Refresh Probes
        </button>
      </div>

      <div className="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-4">
        {components.map(({ comp, icon: Icon }) => (
          <div key={comp.name} className="rounded-xl border border-slate-800/80 bg-[#0B1120] p-5">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2 text-xs font-semibold text-slate-200">
                <Icon className="h-4 w-4 text-cyan-400" />
                {comp.name}
              </div>
              <span
                className={`rounded border px-2 py-0.5 text-[10px] font-semibold ${
                  comp.status === 'UP'
                    ? 'border-emerald-500/40 bg-emerald-500/15 text-emerald-300'
                    : 'border-amber-500/40 bg-amber-500/15 text-amber-300'
                }`}
              >
                {comp.status}
              </span>
            </div>
            <div className="mt-2 font-mono text-xs text-cyan-300">{comp.mode}</div>
            <p className="mt-1 text-[11px] text-slate-400">{comp.detail}</p>
          </div>
        ))}
      </div>

      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        <div className="rounded-xl border border-slate-800/80 bg-[#0B1120] p-4">
          <div className="flex items-center gap-1.5 text-xs text-slate-400"><Activity className="h-3.5 w-3.5 text-cyan-400" /> Throughput</div>
          <div className="mt-1.5 font-mono text-xl font-semibold text-slate-100">{health.throughputPerMinute} / min</div>
        </div>
        <div className="rounded-xl border border-slate-800/80 bg-[#0B1120] p-4">
          <div className="text-xs text-slate-400">Queue Backlog</div>
          <div className="mt-1.5 font-mono text-xl font-semibold text-slate-100">{health.queueBacklog}</div>
        </div>
        <div className="rounded-xl border border-slate-800/80 bg-[#0B1120] p-4">
          <div className="text-xs text-slate-400">Dead Letter Events</div>
          <div className="mt-1.5 font-mono text-xl font-semibold text-amber-300">{health.deadLetterCount}</div>
        </div>
        <div className="rounded-xl border border-slate-800/80 bg-[#0B1120] p-4">
          <div className="text-xs text-slate-400">Invariant Compliance</div>
          <div className="mt-1.5 font-mono text-xl font-semibold text-emerald-300">{invariants.complianceRate.toFixed(2)}%</div>
        </div>
      </div>

      <div className="rounded-xl border border-slate-800/80 bg-[#0B1120] p-5">
        <div className="mb-4 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <ShieldCheck className="h-4 w-4 text-emerald-400" />
            <h3 className="text-sm font-semibold text-slate-100">Enforced Safety Invariants ({invariants.passedExecutions}/{invariants.totalVerifiedExecutions} executions)</h3>
          </div>
        </div>
        <div className="grid grid-cols-1 gap-2.5 md:grid-cols-2">
          {invariants.platformChecks.map((inv) => (
            <div key={inv.invariantId} className="flex items-start gap-3 rounded-lg border border-slate-800 bg-[#10182B] p-3 text-xs">
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-400" />
              <div>
                <div className="font-semibold text-slate-100">
                  <span className="mr-1.5 font-mono text-cyan-300">{inv.invariantId}</span>
                  {inv.name}
                </div>
                <div className="mt-0.5 text-[11px] text-slate-400">{inv.detail}</div>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
