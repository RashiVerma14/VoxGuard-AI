import React, { useState } from 'react';
import { Lock, ShieldCheck, UserCheck } from 'lucide-react';
import { api, setAuthToken } from '../api/client';
import type { UserProfile } from '../types';

interface LoginViewProps {
  onAuthenticated: (user: UserProfile) => void;
}

const DEMO_ACCOUNTS = [
  { label: 'Admin', username: 'admin', password: 'Admin@VoxGuard2026!', desc: 'Full policy & governance access' },
  { label: 'Analyst', username: 'analyst', password: 'Analyst@VoxGuard2026!', desc: 'Alerts, transcripts & simulation' },
  { label: 'Viewer', username: 'viewer', password: 'Viewer@VoxGuard2026!', desc: 'Read-only, PII masked transcripts' },
];

export function LoginView({ onAuthenticated }: LoginViewProps) {
  const [username, setUsername] = useState('admin');
  const [password, setPassword] = useState('Admin@VoxGuard2026!');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const res = await api.login(username, password);
      setAuthToken(res.token);
      onAuthenticated(res.user);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Sign-in failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="flex min-h-screen items-center justify-center bg-[#060A13] px-4">
      <div className="w-full max-w-md rounded-2xl border border-slate-800 bg-[#0B1120] p-8 shadow-2xl">
        <div className="mb-6 flex items-center gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl border border-cyan-500/30 bg-cyan-500/10 text-cyan-300">
            <ShieldCheck className="h-5 w-5" />
          </div>
          <div>
            <h1 className="text-lg font-semibold tracking-tight text-slate-100">VoxGuard AI</h1>
            <p className="text-xs text-slate-400">Autonomous Voice Agent Safety &amp; Invariant Platform</p>
          </div>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="mb-1.5 block text-xs font-medium text-slate-300">Username</label>
            <input
              type="text"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              className="w-full rounded-lg border border-slate-700/80 bg-[#060A13] px-3 py-2 text-sm text-slate-100 outline-none focus:border-cyan-500"
              required
            />
          </div>
          <div>
            <label className="mb-1.5 block text-xs font-medium text-slate-300">Password</label>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="w-full rounded-lg border border-slate-700/80 bg-[#060A13] px-3 py-2 text-sm text-slate-100 outline-none focus:border-cyan-500"
              required
            />
          </div>

          {error && (
            <div className="rounded-lg border border-rose-500/30 bg-rose-950/40 px-3 py-2 text-xs text-rose-200">
              {error}
            </div>
          )}

          <button
            type="submit"
            disabled={loading}
            className="flex w-full items-center justify-center gap-2 rounded-lg bg-cyan-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-cyan-500 disabled:opacity-50"
          >
            <Lock className="h-4 w-4" />
            {loading ? 'Authenticating...' : 'Sign In to Console'}
          </button>
        </form>

        <div className="mt-6 border-t border-slate-800/80 pt-5">
          <p className="mb-2.5 flex items-center gap-1.5 text-[11px] font-medium uppercase tracking-wider text-slate-400">
            <UserCheck className="h-3.5 w-3.5 text-cyan-400" />
            Quick RBAC Demo Profiles
          </p>
          <div className="grid grid-cols-3 gap-2">
            {DEMO_ACCOUNTS.map((acc) => (
              <button
                key={acc.username}
                type="button"
                onClick={() => {
                  setUsername(acc.username);
                  setPassword(acc.password);
                }}
                className="rounded-lg border border-slate-800 bg-[#10182B] p-2 text-left transition hover:border-cyan-500/40"
              >
                <div className="text-xs font-semibold text-slate-200">{acc.label}</div>
                <div className="mt-0.5 text-[10px] leading-tight text-slate-400">{acc.desc}</div>
              </button>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
