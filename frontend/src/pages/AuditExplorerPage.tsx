import React, { useEffect, useState } from 'react';
import { ChevronLeft, ChevronRight, Search, X } from 'lucide-react';
import { api } from '../api/client';
import type { AuditRecord, PagedResponse } from '../types';
import { ErrorBanner, LoadingPanel, OutcomeBadge, RiskScorePill, StatusIcon } from '../components/Badges';

export function AuditExplorerPage() {
  const [data, setData] = useState<PagedResponse<AuditRecord> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [aiSuccess, setAiSuccess] = useState('');
  const [page, setPage] = useState(0);
  const [selected, setSelected] = useState<AuditRecord | null>(null);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      setData(await api.getAuditRecords({ search: search || undefined, aiSuccess, page, size: 12 }));
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to load audit records');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, [page, aiSuccess]);

  return (
    <div className="space-y-5">
      <div>
        <h2 className="text-xl font-semibold tracking-tight text-slate-100">Audit Explorer</h2>
        <p className="text-xs text-slate-400">Immutable execution trace: policy bundle versions, rule vs AI outputs, retries, and invariants</p>
      </div>

      <div className="flex flex-wrap items-center gap-3 rounded-xl border border-slate-800/80 bg-[#0B1120] p-3">
        <div className="relative flex-1 min-w-[220px]">
          <Search className="absolute left-3 top-2.5 h-4 w-4 text-slate-500" />
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && (setPage(0), load())}
            placeholder="Filter by conversation ID or agent..."
            className="w-full rounded-lg border border-slate-800 bg-[#060A13] py-1.5 pl-9 pr-3 text-xs text-slate-100 outline-none focus:border-cyan-500"
          />
        </div>
        <select
          value={aiSuccess}
          onChange={(e) => { setPage(0); setAiSuccess(e.target.value); }}
          className="rounded-lg border border-slate-800 bg-[#060A13] px-3 py-1.5 text-xs text-slate-200"
        >
          <option value="">All AI Statuses</option>
          <option value="true">AI Succeeded</option>
          <option value="false">AI Failed / Fallback</option>
        </select>
        <button onClick={() => { setPage(0); load(); }} className="rounded-lg bg-cyan-600 px-3 py-1.5 text-xs font-semibold text-white">
          Search
        </button>
      </div>

      {error && <ErrorBanner error={error} onRetry={load} />}
      {loading && <LoadingPanel message="Loading analysis audit trail..." />}

      {!loading && data && (
        <div className="overflow-hidden rounded-xl border border-slate-800/80 bg-[#0B1120]">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b border-slate-800 bg-[#10182B] text-[11px] uppercase text-slate-400">
                <tr>
                  <th className="px-4 py-3">Conversation</th>
                  <th className="px-4 py-3">Policy Bundle</th>
                  <th className="px-4 py-3">AI Provider</th>
                  <th className="px-4 py-3">AI OK</th>
                  <th className="px-4 py-3">Invariants</th>
                  <th className="px-4 py-3">Outcome</th>
                  <th className="px-4 py-3">Risk</th>
                  <th className="px-4 py-3">Duration</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/60">
                {data.content.map((r) => (
                  <tr key={r.id} onClick={() => setSelected(r)} className="cursor-pointer hover:bg-[#131C33]">
                    <td className="px-4 py-3 font-mono text-cyan-300">{r.conversationId}</td>
                    <td className="px-4 py-3 font-mono text-slate-300">v{r.policyBundleVersion}</td>
                    <td className="px-4 py-3 text-slate-300">{r.aiProvider}</td>
                    <td className="px-4 py-3"><StatusIcon ok={r.aiAnalysisSucceeded} /></td>
                    <td className="px-4 py-3"><StatusIcon ok={r.invariantsPassed} /></td>
                    <td className="px-4 py-3"><OutcomeBadge outcome={r.analysisOutcome} /></td>
                    <td className="px-4 py-3"><RiskScorePill score={r.finalRiskScore} /></td>
                    <td className="px-4 py-3 font-mono text-slate-400">{r.processingDurationMs}ms</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="flex items-center justify-between border-t border-slate-800 px-4 py-3 text-xs text-slate-400">
            <span>Page {data.page + 1} of {Math.max(1, data.totalPages)} ({data.totalElements} audit traces)</span>
            <div className="flex gap-2">
              <button disabled={data.page === 0} onClick={() => setPage((p) => p - 1)} className="rounded border border-slate-700 p-1 disabled:opacity-40">
                <ChevronLeft className="h-4 w-4" />
              </button>
              <button disabled={data.last} onClick={() => setPage((p) => p + 1)} className="rounded border border-slate-700 p-1 disabled:opacity-40">
                <ChevronRight className="h-4 w-4" />
              </button>
            </div>
          </div>
        </div>
      )}

      {selected && (
        <div className="fixed inset-0 z-50 flex justify-end bg-black/60 backdrop-blur-sm">
          <div className="flex h-full w-full max-w-2xl flex-col border-l border-slate-800 bg-[#0B1120]">
            <div className="flex items-center justify-between border-b border-slate-800 px-6 py-4">
              <div>
                <h3 className="font-mono text-sm font-semibold text-cyan-300">Audit Trace — {selected.conversationId}</h3>
                <p className="text-xs text-slate-400">
                  Attempt #{selected.attemptNumber} &bull; {selected.aiProvider} ({selected.aiModel}) &bull; {selected.processingDurationMs}ms
                </p>
              </div>
              <button onClick={() => setSelected(null)} className="text-slate-400 hover:text-white"><X className="h-5 w-5" /></button>
            </div>
            <div className="flex-1 space-y-4 overflow-y-auto p-6 text-xs">
              {selected.errorDetails && (
                <div className="rounded-lg border border-amber-500/30 bg-amber-950/30 p-3 text-amber-200">
                  <strong>Provider Error:</strong> {selected.errorDetails}
                </div>
              )}
              <div>
                <h4 className="mb-1.5 font-semibold uppercase tracking-wider text-slate-400">Deterministic Rule Engine Output</h4>
                <pre className="max-h-48 overflow-auto rounded-lg border border-slate-800 bg-[#060A13] p-3 font-mono text-[11px] text-slate-200">
                  {selected.ruleEngineResultsJson}
                </pre>
              </div>
              <div>
                <h4 className="mb-1.5 font-semibold uppercase tracking-wider text-slate-400">LLM Findings Output</h4>
                <pre className="max-h-48 overflow-auto rounded-lg border border-slate-800 bg-[#060A13] p-3 font-mono text-[11px] text-slate-200">
                  {selected.llmFindingsJson}
                </pre>
              </div>
              <div>
                <h4 className="mb-1.5 font-semibold uppercase tracking-wider text-slate-400">Invariant Verification Report</h4>
                <pre className="max-h-60 overflow-auto rounded-lg border border-slate-800 bg-[#060A13] p-3 font-mono text-[11px] text-emerald-200">
                  {selected.invariantReportJson}
                </pre>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
