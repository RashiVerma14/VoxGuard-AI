import React, { useEffect, useState } from 'react';
import { CheckCircle, ChevronLeft, ChevronRight, ShieldAlert, UserPlus, X } from 'lucide-react';
import { api } from '../api/client';
import type { AlertDetail, AlertStatus, PagedResponse, Role, SafetyAlert, Severity } from '../types';
import { AlertStatusBadge, EmptyState, ErrorBanner, LoadingPanel, SeverityBadge } from '../components/Badges';

export function AlertsPage({ role }: { role: Role }) {
  const [data, setData] = useState<PagedResponse<SafetyAlert> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [statusFilter, setStatusFilter] = useState<AlertStatus | ''>('');
  const [severityFilter, setSeverityFilter] = useState<Severity | ''>('');
  const [page, setPage] = useState(0);

  const [detail, setDetail] = useState<AlertDetail | null>(null);
  const [noteInput, setNoteInput] = useState('');
  const [assigneeInput, setAssigneeInput] = useState('analyst');

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      setData(await api.getAlerts({ status: statusFilter, severity: severityFilter, page, size: 12 }));
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to load alerts');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, [page, statusFilter, severityFilter]);

  const openDetail = async (id: string) => {
    try {
      setDetail(await api.getAlertDetail(id));
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to load alert detail');
    }
  };

  const act = async (fn: () => Promise<SafetyAlert>) => {
    if (!detail) return;
    try {
      await fn();
      setNoteInput('');
      setDetail(await api.getAlertDetail(detail.alert.id));
      load();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Alert action failed');
    }
  };

  return (
    <div className="space-y-5">
      <div>
        <h2 className="text-xl font-semibold tracking-tight text-slate-100">Alert Center</h2>
        <p className="text-xs text-slate-400">Incident triage, duplicate suppression, escalation, and immutable investigation trails</p>
      </div>

      <div className="flex flex-wrap items-center gap-3 rounded-xl border border-slate-800/80 bg-[#0B1120] p-3">
        <select
          value={statusFilter}
          onChange={(e) => { setPage(0); setStatusFilter(e.target.value as AlertStatus | ''); }}
          className="rounded-lg border border-slate-800 bg-[#060A13] px-3 py-1.5 text-xs text-slate-200"
        >
          <option value="">All Statuses</option>
          <option value="OPEN">OPEN</option>
          <option value="ESCALATED">ESCALATED</option>
          <option value="ACKNOWLEDGED">ACKNOWLEDGED</option>
          <option value="RESOLVED">RESOLVED</option>
        </select>
        <select
          value={severityFilter}
          onChange={(e) => { setPage(0); setSeverityFilter(e.target.value as Severity | ''); }}
          className="rounded-lg border border-slate-800 bg-[#060A13] px-3 py-1.5 text-xs text-slate-200"
        >
          <option value="">All Severities</option>
          <option value="CRITICAL">CRITICAL</option>
          <option value="HIGH">HIGH</option>
        </select>
      </div>

      {error && <ErrorBanner error={error} onRetry={load} />}
      {loading && <LoadingPanel message="Loading active safety alerts..." />}
      {!loading && data && data.content.length === 0 && (
        <EmptyState title="No alerts match filter" subtitle="Critical and high-severity violations automatically create tracked incidents." />
      )}

      {!loading && data && data.content.length > 0 && (
        <div className="overflow-hidden rounded-xl border border-slate-800/80 bg-[#0B1120]">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b border-slate-800 bg-[#10182B] text-[11px] uppercase text-slate-400">
                <tr>
                  <th className="px-4 py-3">Severity</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Incident Title</th>
                  <th className="px-4 py-3">Conversation</th>
                  <th className="px-4 py-3">Assigned</th>
                  <th className="px-4 py-3">Escalation</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/60">
                {data.content.map((a) => (
                  <tr key={a.id} onClick={() => openDetail(a.id)} className="cursor-pointer hover:bg-[#131C33]">
                    <td className="px-4 py-3"><SeverityBadge severity={a.severity} /></td>
                    <td className="px-4 py-3"><AlertStatusBadge status={a.status} /></td>
                    <td className="px-4 py-3 font-medium text-slate-100">{a.title}</td>
                    <td className="px-4 py-3 font-mono text-cyan-300">{a.conversationId}</td>
                    <td className="px-4 py-3 text-slate-300">{a.assignedTo || 'Unassigned'}</td>
                    <td className="px-4 py-3 font-mono text-slate-400">L{a.escalationLevel}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="flex items-center justify-between border-t border-slate-800 px-4 py-3 text-xs text-slate-400">
            <span>Page {data.page + 1} of {Math.max(1, data.totalPages)} ({data.totalElements} alerts)</span>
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

      {detail && (
        <div className="fixed inset-0 z-50 flex justify-end bg-black/60 backdrop-blur-sm">
          <div className="flex h-full w-full max-w-xl flex-col border-l border-slate-800 bg-[#0B1120]">
            <div className="flex items-center justify-between border-b border-slate-800 px-6 py-4">
              <div>
                <div className="flex items-center gap-2">
                  <SeverityBadge severity={detail.alert.severity} />
                  <AlertStatusBadge status={detail.alert.status} />
                </div>
                <h3 className="mt-1.5 text-sm font-semibold text-slate-100">{detail.alert.title}</h3>
              </div>
              <button onClick={() => setDetail(null)} className="text-slate-400 hover:text-white"><X className="h-5 w-5" /></button>
            </div>

            <div className="flex-1 space-y-5 overflow-y-auto p-6 text-xs">
              <div className="rounded-xl border border-slate-800 bg-[#10182B] p-4">
                <div className="text-slate-300">{detail.alert.description}</div>
                <div className="mt-3 flex flex-wrap gap-4 font-mono text-[11px] text-slate-400">
                  <span>Conv: {detail.alert.conversationId}</span>
                  <span>Policy: {detail.alert.policyId}</span>
                  <span>Occurrences: {detail.alert.occurrenceCount}</span>
                </div>
              </div>

              {role !== 'VIEWER' && (
                <div className="space-y-3 rounded-xl border border-slate-800 bg-[#10182B] p-4">
                  <div className="flex gap-2">
                    <input
                      value={assigneeInput}
                      onChange={(e) => setAssigneeInput(e.target.value)}
                      placeholder="Assignee username"
                      className="flex-1 rounded-lg border border-slate-700 bg-[#060A13] px-3 py-1.5 text-xs text-slate-100"
                    />
                    <button
                      onClick={() => act(() => api.assignAlert(detail.alert.id, assigneeInput, noteInput))}
                      className="inline-flex items-center gap-1 rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 font-medium text-slate-200 hover:bg-slate-700"
                    >
                      <UserPlus className="h-3.5 w-3.5" /> Assign
                    </button>
                  </div>
                  <textarea
                    value={noteInput}
                    onChange={(e) => setNoteInput(e.target.value)}
                    placeholder="Investigation note or resolution summary..."
                    rows={2}
                    className="w-full rounded-lg border border-slate-700 bg-[#060A13] px-3 py-1.5 text-xs text-slate-100"
                  />
                  <div className="flex flex-wrap gap-2">
                    <button
                      onClick={() => act(() => api.acknowledgeAlert(detail.alert.id, noteInput))}
                      className="rounded-lg border border-cyan-500/40 bg-cyan-500/15 px-3 py-1.5 font-medium text-cyan-200 hover:bg-cyan-500/25"
                    >
                      Acknowledge
                    </button>
                    <button
                      onClick={() => act(() => api.escalateAlert(detail.alert.id, noteInput))}
                      className="inline-flex items-center gap-1 rounded-lg border border-violet-500/40 bg-violet-500/15 px-3 py-1.5 font-medium text-violet-200 hover:bg-violet-500/25"
                    >
                      <ShieldAlert className="h-3.5 w-3.5" /> Escalate
                    </button>
                    <button
                      onClick={() => act(() => api.resolveAlert(detail.alert.id, noteInput))}
                      className="inline-flex items-center gap-1 rounded-lg border border-emerald-500/40 bg-emerald-500/15 px-3 py-1.5 font-medium text-emerald-200 hover:bg-emerald-500/25"
                    >
                      <CheckCircle className="h-3.5 w-3.5" /> Resolve
                    </button>
                  </div>
                </div>
              )}

              <div>
                <h4 className="mb-2 text-[11px] font-semibold uppercase tracking-wider text-slate-400">Audit Trail</h4>
                <div className="space-y-2">
                  {detail.history.map((h) => (
                    <div key={h.id} className="rounded-lg border border-slate-800 bg-[#080E1C] p-3">
                      <div className="flex items-center justify-between">
                        <span className="font-semibold text-cyan-300">{h.action}</span>
                        <span className="text-[11px] text-slate-500">{new Date(h.createdAt).toLocaleString()}</span>
                      </div>
                      <div className="mt-1 text-slate-300">{h.note}</div>
                      <div className="mt-1 text-[10px] text-slate-500">Actor: {h.actor}</div>
                    </div>
                  ))}
                </div>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
