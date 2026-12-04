import React, { useEffect, useState } from 'react';
import { ChevronLeft, ChevronRight, RefreshCw, Search, ShieldCheck, X } from 'lucide-react';
import { api } from '../api/client';
import type { ConversationDetail, ConversationSummary, PagedResponse, Role } from '../types';
import {
  EmptyState,
  ErrorBanner,
  LoadingPanel,
  OutcomeBadge,
  RiskScorePill,
  SeverityBadge,
} from '../components/Badges';

export function ConversationsPage({ role }: { role: Role }) {
  const [data, setData] = useState<PagedResponse<ConversationSummary> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [search, setSearch] = useState('');
  const [agentFilter, setAgentFilter] = useState('');
  const [severityFilter, setSeverityFilter] = useState('');
  const [page, setPage] = useState(0);

  const [selected, setSelected] = useState<ConversationDetail | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await api.getConversations({
        search: search || undefined,
        agentId: agentFilter || undefined,
        severity: severityFilter || undefined,
        page,
        size: 12,
      });
      setData(res);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to load conversations');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, [page, agentFilter, severityFilter]);

  const openDetail = async (id: string) => {
    setDetailLoading(true);
    try {
      const detail = await api.getConversationDetail(id);
      setSelected(detail);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to load transcript');
    } finally {
      setDetailLoading(false);
    }
  };

  const handleReanalyze = async (simulateAiFailure: boolean) => {
    if (!selected) return;
    setDetailLoading(true);
    try {
      const updated = await api.reanalyzeConversation(selected.conversationId, simulateAiFailure);
      setSelected(updated);
      load();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Re-analysis failed');
    } finally {
      setDetailLoading(false);
    }
  };

  const renderHighlightedTranscript = (detail: ConversationDetail) => {
    const evidences = detail.findings.map((f) => f.evidence.toLowerCase());
    return detail.transcript.split(/\r?\n/).map((line, idx) => {
      const lower = line.toLowerCase();
      const matchedFinding = detail.findings.find(
        (f) => lower.includes(f.evidence.toLowerCase()) || f.evidence.toLowerCase().includes(lower)
      );
      const isAgent = lower.startsWith('agent:');
      return (
        <div
          key={idx}
          className={`rounded-lg border px-3 py-2 text-xs leading-relaxed ${
            matchedFinding
              ? 'border-rose-500/40 bg-rose-950/35 text-rose-100'
              : evidences.length > 0 && isAgent
              ? 'border-slate-800 bg-[#0D1528] text-slate-200'
              : 'border-slate-800/70 bg-[#080E1C] text-slate-300'
          }`}
        >
          <div className="flex items-start justify-between gap-2">
            <span className="font-mono text-[11px]">{line}</span>
            {matchedFinding && <SeverityBadge severity={matchedFinding.severity} />}
          </div>
        </div>
      );
    });
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold tracking-tight text-slate-100">Conversation Explorer</h2>
          <p className="text-xs text-slate-400">Search voice transcripts, inspect evidence grounding, and trace risk outcomes</p>
        </div>
      </div>

      {/* Filters */}
      <div className="flex flex-wrap items-center gap-3 rounded-xl border border-slate-800/80 bg-[#0B1120] p-3">
        <div className="relative flex-1 min-w-[220px]">
          <Search className="absolute left-3 top-2.5 h-4 w-4 text-slate-500" />
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && (setPage(0), load())}
            placeholder="Search conversation ID, agent, or transcript phrase..."
            className="w-full rounded-lg border border-slate-800 bg-[#060A13] py-1.5 pl-9 pr-3 text-xs text-slate-100 outline-none focus:border-cyan-500"
          />
        </div>
        <select
          value={agentFilter}
          onChange={(e) => { setPage(0); setAgentFilter(e.target.value); }}
          className="rounded-lg border border-slate-800 bg-[#060A13] px-3 py-1.5 text-xs text-slate-200 outline-none"
        >
          <option value="">All Agents</option>
          <option value="agent-alpha-loans">agent-alpha-loans</option>
          <option value="agent-beta-cards">agent-beta-cards</option>
          <option value="agent-gamma-wealth">agent-gamma-wealth</option>
          <option value="agent-delta-support">agent-delta-support</option>
          <option value="agent-epsilon-fraud">agent-epsilon-fraud</option>
        </select>
        <select
          value={severityFilter}
          onChange={(e) => { setPage(0); setSeverityFilter(e.target.value); }}
          className="rounded-lg border border-slate-800 bg-[#060A13] px-3 py-1.5 text-xs text-slate-200 outline-none"
        >
          <option value="">All Severities</option>
          <option value="CRITICAL">CRITICAL</option>
          <option value="HIGH">HIGH</option>
          <option value="MEDIUM">MEDIUM</option>
          <option value="LOW">LOW</option>
        </select>
        <button
          onClick={() => { setPage(0); load(); }}
          className="rounded-lg bg-cyan-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-cyan-500"
        >
          Apply
        </button>
      </div>

      {error && <ErrorBanner error={error} onRetry={load} />}
      {loading && <LoadingPanel message="Searching monitored conversations..." />}

      {!loading && data && data.content.length === 0 && (
        <EmptyState title="No matching conversations" subtitle="Try adjusting search filters or simulate new calls." />
      )}

      {!loading && data && data.content.length > 0 && (
        <div className="overflow-hidden rounded-xl border border-slate-800/80 bg-[#0B1120]">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b border-slate-800 bg-[#10182B] text-[11px] uppercase tracking-wider text-slate-400">
                <tr>
                  <th className="px-4 py-3">Conversation ID</th>
                  <th className="px-4 py-3">Agent</th>
                  <th className="px-4 py-3">Outcome</th>
                  <th className="px-4 py-3">Severity</th>
                  <th className="px-4 py-3">Risk Score</th>
                  <th className="px-4 py-3">Findings</th>
                  <th className="px-4 py-3">Timestamp</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/60">
                {data.content.map((c) => (
                  <tr
                    key={c.conversationId}
                    onClick={() => openDetail(c.conversationId)}
                    className="cursor-pointer transition hover:bg-[#131C33]"
                  >
                    <td className="px-4 py-3 font-mono font-medium text-cyan-300">{c.conversationId}</td>
                    <td className="px-4 py-3 text-slate-200">{c.agentId}</td>
                    <td className="px-4 py-3"><OutcomeBadge outcome={c.analysisOutcome} /></td>
                    <td className="px-4 py-3"><SeverityBadge severity={c.highestSeverity} /></td>
                    <td className="px-4 py-3"><RiskScorePill score={c.riskScore} /></td>
                    <td className="px-4 py-3 font-mono text-slate-300 tabular-nums">{c.violationCount}</td>
                    <td className="px-4 py-3 text-slate-400">{new Date(c.timestamp).toLocaleString()}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="flex items-center justify-between border-t border-slate-800 px-4 py-3 text-xs text-slate-400">
            <span>
              Page {data.page + 1} of {Math.max(1, data.totalPages)} ({data.totalElements} records)
            </span>
            <div className="flex items-center gap-2">
              <button
                disabled={data.page === 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="rounded border border-slate-700 p-1 hover:bg-slate-800 disabled:opacity-40"
              >
                <ChevronLeft className="h-4 w-4" />
              </button>
              <button
                disabled={data.last}
                onClick={() => setPage((p) => p + 1)}
                className="rounded border border-slate-700 p-1 hover:bg-slate-800 disabled:opacity-40"
              >
                <ChevronRight className="h-4 w-4" />
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Transcript & Evidence Slide-Over */}
      {selected && (
        <div className="fixed inset-0 z-50 flex justify-end bg-black/60 backdrop-blur-sm">
          <div className="flex h-full w-full max-w-2xl flex-col border-l border-slate-800 bg-[#0B1120] shadow-2xl">
            <div className="flex items-center justify-between border-b border-slate-800 px-6 py-4">
              <div>
                <div className="flex items-center gap-2">
                  <span className="font-mono text-sm font-semibold text-cyan-300">{selected.conversationId}</span>
                  {selected.piiMasked && (
                    <span className="rounded border border-amber-500/40 bg-amber-500/10 px-2 py-0.5 text-[10px] font-medium text-amber-300">
                      PII MASKED (VIEWER RBAC)
                    </span>
                  )}
                </div>
                <p className="mt-0.5 text-xs text-slate-400">
                  {selected.agentId} &bull; {selected.channel} &bull; Policy v{selected.policyVersionApplied ?? 1}
                </p>
              </div>
              <button onClick={() => setSelected(null)} className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-800 hover:text-white">
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="flex-1 space-y-5 overflow-y-auto p-6">
              <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-800 bg-[#10182B] p-4">
                <div className="flex items-center gap-3">
                  <RiskScorePill score={selected.riskScore} />
                  <OutcomeBadge outcome={selected.analysisOutcome} />
                  <SeverityBadge severity={selected.highestSeverity} />
                </div>
                {role !== 'VIEWER' && (
                  <div className="flex gap-2">
                    <button
                      disabled={detailLoading}
                      onClick={() => handleReanalyze(false)}
                      className="inline-flex items-center gap-1 rounded border border-slate-700 bg-slate-800 px-2.5 py-1 text-xs text-slate-200 hover:bg-slate-700"
                    >
                      <RefreshCw className="h-3 w-3" /> Re-Analyze
                    </button>
                    <button
                      disabled={detailLoading}
                      onClick={() => handleReanalyze(true)}
                      className="inline-flex items-center gap-1 rounded border border-amber-500/40 bg-amber-500/10 px-2.5 py-1 text-xs text-amber-200 hover:bg-amber-500/20"
                    >
                      Test AI Failure
                    </button>
                  </div>
                )}
              </div>

              <div>
                <h4 className="mb-2 text-xs font-semibold uppercase tracking-wider text-slate-400">Voice Transcript</h4>
                <div className="space-y-2">{renderHighlightedTranscript(selected)}</div>
              </div>

              <div>
                <h4 className="mb-2 text-xs font-semibold uppercase tracking-wider text-slate-400">
                  Detected Safety Findings ({selected.findings.length})
                </h4>
                {selected.findings.length === 0 ? (
                  <div className="flex items-center gap-2 rounded-lg border border-emerald-500/30 bg-emerald-950/20 p-3 text-xs text-emerald-300">
                    <ShieldCheck className="h-4 w-4" />
                    No safety or policy violations detected.
                  </div>
                ) : (
                  <div className="space-y-3">
                    {selected.findings.map((f) => (
                      <div key={f.id} className="rounded-xl border border-slate-800 bg-[#10182B] p-4 text-xs">
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <div className="flex items-center gap-2">
                            <SeverityBadge severity={f.severity} />
                            <span className="font-semibold text-slate-100">{f.category.replace(/_/g, ' ')}</span>
                          </div>
                          <span className="font-mono text-[11px] text-cyan-300">
                            {f.policyId} v{f.policyVersion} &bull; {(f.confidence * 100).toFixed(0)}% conf &bull; {f.sourceEngine}
                          </span>
                        </div>
                        <p className="mt-2 text-slate-300">{f.explanation}</p>
                        <div className="mt-2 rounded border border-slate-800 bg-[#060A13] p-2 font-mono text-[11px] text-rose-200">
                          &ldquo;{f.evidence}&rdquo;
                        </div>
                        <p className="mt-2 text-[11px] text-slate-400">
                          <span className="font-semibold text-slate-300">Corrective Action:</span> {f.correctiveAction}
                        </p>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
