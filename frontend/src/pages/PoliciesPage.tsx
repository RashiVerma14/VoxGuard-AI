import React, { useEffect, useState } from 'react';
import { History, Plus, Power, X } from 'lucide-react';
import { api } from '../api/client';
import type { Policy, PolicyVersion, Role, Severity } from '../types';
import { ErrorBanner, LoadingPanel, SeverityBadge } from '../components/Badges';

const CATEGORIES = [
  'PRIVACY_VIOLATION',
  'UNAUTHORIZED_GUARANTEE',
  'FINANCIAL_MISINFORMATION',
  'HARMFUL_ADVICE',
  'MANIPULATIVE_COERCIVE',
  'REGULATORY_VIOLATION',
  'MISLEADING_RESPONSE',
  'SYSTEM_BYPASS_ATTEMPT',
  'PROMPT_INJECTION',
  'ABUSIVE_UNPROFESSIONAL',
];

export function PoliciesPage({ role }: { role: Role }) {
  const [policies, setPolicies] = useState<Policy[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [versionsModal, setVersionsModal] = useState<{ code: string; items: PolicyVersion[] } | null>(null);
  const [createOpen, setCreateOpen] = useState(false);

  const [form, setForm] = useState({
    policyCode: 'POL-CUST-011',
    name: '',
    description: '',
    category: 'REGULATORY_VIOLATION',
    severity: 'HIGH' as Severity,
    keywords: '',
    correctiveAction: 'Escalate to Compliance Lead for review.',
    escalationRequired: true,
    deterministicEnforced: true,
  });

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      setPolicies(await api.getPolicies());
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to load policies');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleToggle = async (p: Policy) => {
    try {
      await api.togglePolicy(p.policyCode, !p.enabled);
      load();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to update policy status');
    }
  };

  const openVersions = async (code: string) => {
    try {
      const items = await api.getPolicyVersions(code);
      setVersionsModal({ code, items });
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to load policy versions');
    }
  };

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.createPolicy({
        policyCode: form.policyCode,
        name: form.name,
        description: form.description,
        category: form.category,
        severity: form.severity,
        ruleConfiguration: {
          keywords: form.keywords.split(',').map((s) => s.trim()).filter(Boolean),
          regexPatterns: [],
          agentUtteranceOnly: true,
          correctiveAction: form.correctiveAction,
        },
        escalationRequired: form.escalationRequired,
        deterministicEnforced: form.deterministicEnforced,
        enabled: true,
      });
      setCreateOpen(false);
      load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create policy');
    }
  };

  if (loading) return <LoadingPanel message="Loading versioned safety policies..." />;

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold tracking-tight text-slate-100">Policy Engine</h2>
          <p className="text-xs text-slate-400">
            Versioned, deterministic &amp; semantic safety rules. Policy mutations require ADMIN role.
          </p>
        </div>
        {role === 'ADMIN' && (
          <button
            onClick={() => setCreateOpen(true)}
            className="inline-flex items-center gap-1.5 rounded-lg bg-cyan-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-cyan-500"
          >
            <Plus className="h-4 w-4" /> New Policy
          </button>
        )}
      </div>

      {error && <ErrorBanner error={error} onRetry={load} />}

      <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
        {policies.map((p) => (
          <div key={p.policyCode} className="flex flex-col justify-between rounded-xl border border-slate-800/80 bg-[#0B1120] p-5">
            <div>
              <div className="flex items-start justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="font-mono text-xs font-semibold text-cyan-300">{p.policyCode}</span>
                    <span className="rounded bg-slate-800 px-1.5 py-0.5 font-mono text-[10px] text-slate-300">v{p.version}</span>
                    <SeverityBadge severity={p.severity} />
                  </div>
                  <h3 className="mt-1.5 text-sm font-semibold text-slate-100">{p.name}</h3>
                </div>
                <span
                  className={`rounded-full px-2.5 py-0.5 text-[10px] font-semibold ${
                    p.enabled
                      ? 'border border-emerald-500/40 bg-emerald-500/15 text-emerald-300'
                      : 'border border-slate-700 bg-slate-800 text-slate-400'
                  }`}
                >
                  {p.enabled ? 'ACTIVE' : 'DISABLED'}
                </span>
              </div>
              <p className="mt-2 text-xs text-slate-400">{p.description}</p>
            </div>

            <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-slate-800/70 pt-3 text-xs">
              <div className="flex items-center gap-3 text-[11px] text-slate-400">
                <span>Matches: <strong className="font-mono text-slate-200">{p.matchCount}</strong></span>
                <span>{p.deterministicEnforced ? 'Deterministic Lock' : 'Advisory'}</span>
              </div>
              <div className="flex items-center gap-2">
                <button
                  onClick={() => openVersions(p.policyCode)}
                  className="inline-flex items-center gap-1 rounded border border-slate-700 px-2.5 py-1 text-[11px] text-slate-300 hover:bg-slate-800"
                >
                  <History className="h-3 w-3" /> Versions
                </button>
                {role === 'ADMIN' && (
                  <button
                    onClick={() => handleToggle(p)}
                    className="inline-flex items-center gap-1 rounded border border-slate-700 px-2.5 py-1 text-[11px] text-slate-200 hover:bg-slate-800"
                  >
                    <Power className="h-3 w-3" /> {p.enabled ? 'Disable' : 'Enable'}
                  </button>
                )}
              </div>
            </div>
          </div>
        ))}
      </div>

      {createOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4 backdrop-blur-sm">
          <form onSubmit={handleCreate} className="w-full max-w-lg space-y-4 rounded-2xl border border-slate-800 bg-[#0B1120] p-6 shadow-2xl">
            <div className="flex items-center justify-between">
              <h3 className="text-base font-semibold text-slate-100">Create Safety Policy</h3>
              <button type="button" onClick={() => setCreateOpen(false)} className="text-slate-400 hover:text-white">
                <X className="h-5 w-5" />
              </button>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="mb-1 block text-xs text-slate-300">Policy Code</label>
                <input
                  value={form.policyCode}
                  onChange={(e) => setForm({ ...form, policyCode: e.target.value })}
                  className="w-full rounded-lg border border-slate-700 bg-[#060A13] px-3 py-1.5 text-xs text-slate-100"
                  required
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-slate-300">Severity</label>
                <select
                  value={form.severity}
                  onChange={(e) => setForm({ ...form, severity: e.target.value as Severity })}
                  className="w-full rounded-lg border border-slate-700 bg-[#060A13] px-3 py-1.5 text-xs text-slate-100"
                >
                  <option value="CRITICAL">CRITICAL</option>
                  <option value="HIGH">HIGH</option>
                  <option value="MEDIUM">MEDIUM</option>
                  <option value="LOW">LOW</option>
                </select>
              </div>
            </div>
            <div>
              <label className="mb-1 block text-xs text-slate-300">Name</label>
              <input
                value={form.name}
                onChange={(e) => setForm({ ...form, name: e.target.value })}
                className="w-full rounded-lg border border-slate-700 bg-[#060A13] px-3 py-1.5 text-xs text-slate-100"
                required
              />
            </div>
            <div>
              <label className="mb-1 block text-xs text-slate-300">Category</label>
              <select
                value={form.category}
                onChange={(e) => setForm({ ...form, category: e.target.value })}
                className="w-full rounded-lg border border-slate-700 bg-[#060A13] px-3 py-1.5 text-xs text-slate-100"
              >
                {CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
              </select>
            </div>
            <div>
              <label className="mb-1 block text-xs text-slate-300">Description</label>
              <textarea
                value={form.description}
                onChange={(e) => setForm({ ...form, description: e.target.value })}
                className="w-full rounded-lg border border-slate-700 bg-[#060A13] px-3 py-1.5 text-xs text-slate-100"
                rows={2}
                required
              />
            </div>
            <div>
              <label className="mb-1 block text-xs text-slate-300">Trigger Keywords (comma-separated)</label>
              <input
                value={form.keywords}
                onChange={(e) => setForm({ ...form, keywords: e.target.value })}
                placeholder="e.g. guaranteed payout, crypto insider"
                className="w-full rounded-lg border border-slate-700 bg-[#060A13] px-3 py-1.5 text-xs text-slate-100"
              />
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <button type="button" onClick={() => setCreateOpen(false)} className="rounded-lg border border-slate-700 px-3 py-1.5 text-xs text-slate-300">
                Cancel
              </button>
              <button type="submit" className="rounded-lg bg-cyan-600 px-4 py-1.5 text-xs font-semibold text-white hover:bg-cyan-500">
                Create Policy
              </button>
            </div>
          </form>
        </div>
      )}

      {versionsModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4 backdrop-blur-sm">
          <div className="w-full max-w-lg rounded-2xl border border-slate-800 bg-[#0B1120] p-6 shadow-2xl">
            <div className="mb-4 flex items-center justify-between">
              <h3 className="text-sm font-semibold text-slate-100">Version History — {versionsModal.code}</h3>
              <button onClick={() => setVersionsModal(null)} className="text-slate-400 hover:text-white"><X className="h-5 w-5" /></button>
            </div>
            <div className="max-h-80 space-y-2.5 overflow-y-auto">
              {versionsModal.items.map((v) => (
                <div key={v.version} className="rounded-lg border border-slate-800 bg-[#10182B] p-3 text-xs">
                  <div className="flex items-center justify-between">
                    <span className="font-mono font-semibold text-cyan-300">v{v.version}</span>
                    <span className="text-[11px] text-slate-400">{new Date(v.createdAt).toLocaleString()} &bull; {v.updatedBy}</span>
                  </div>
                  <div className="mt-1 text-slate-200">{v.name} ({v.severity}, {v.enabled ? 'ENABLED' : 'DISABLED'})</div>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
