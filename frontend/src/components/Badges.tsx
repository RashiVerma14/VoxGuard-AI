import React from 'react';
import { AlertTriangle, CheckCircle2, Info, ShieldAlert, XCircle } from 'lucide-react';
import type { AlertStatus, AnalysisOutcome, Severity } from '../types';

export function SeverityBadge({ severity }: { severity: Severity | string | null | undefined }) {
  if (!severity) {
    return (
      <span className="inline-flex items-center rounded border border-slate-700/80 bg-slate-800/70 px-2 py-0.5 text-[11px] font-medium text-slate-400">
        NONE
      </span>
    );
  }
  const styles: Record<string, string> = {
    CRITICAL: 'border-rose-500/40 bg-rose-500/15 text-rose-300',
    HIGH: 'border-amber-500/40 bg-amber-500/15 text-amber-300',
    MEDIUM: 'border-sky-500/40 bg-sky-500/15 text-sky-300',
    LOW: 'border-slate-600/60 bg-slate-700/40 text-slate-300',
  };
  return (
    <span className={`inline-flex items-center rounded border px-2 py-0.5 text-[11px] font-semibold tracking-wide ${styles[severity] ?? styles.LOW}`}>
      {severity}
    </span>
  );
}

export function AlertStatusBadge({ status }: { status: AlertStatus | string }) {
  const styles: Record<string, string> = {
    OPEN: 'border-rose-500/40 bg-rose-500/15 text-rose-300',
    ESCALATED: 'border-violet-500/40 bg-violet-500/15 text-violet-300',
    ACKNOWLEDGED: 'border-cyan-500/40 bg-cyan-500/15 text-cyan-300',
    RESOLVED: 'border-emerald-500/40 bg-emerald-500/15 text-emerald-300',
  };
  return (
    <span className={`inline-flex items-center rounded border px-2 py-0.5 text-[11px] font-semibold ${styles[status] ?? 'border-slate-700 bg-slate-800 text-slate-300'}`}>
      {status}
    </span>
  );
}

export function OutcomeBadge({ outcome }: { outcome: AnalysisOutcome | string }) {
  const styles: Record<string, string> = {
    SAFE_NO_VIOLATIONS: 'border-emerald-500/35 bg-emerald-500/10 text-emerald-300',
    VIOLATIONS_DETECTED: 'border-rose-500/35 bg-rose-500/10 text-rose-300',
    ANALYSIS_INCOMPLETE: 'border-amber-500/40 bg-amber-500/15 text-amber-300',
    ANALYSIS_FAILED: 'border-rose-600/50 bg-rose-950/60 text-rose-200',
    PENDING: 'border-slate-600/50 bg-slate-800 text-slate-300',
  };
  const label = outcome.replace(/_/g, ' ');
  return (
    <span className={`inline-flex items-center rounded border px-2 py-0.5 text-[11px] font-medium ${styles[outcome] ?? styles.PENDING}`}>
      {label}
    </span>
  );
}

export function LoadingPanel({ message = 'Loading telemetry...' }: { message?: string }) {
  return (
    <div className="flex items-center justify-center rounded-xl border border-slate-800/80 bg-[#0B1120] p-12 text-sm text-slate-400">
      <div className="mr-3 h-4 w-4 animate-spin rounded-full border-2 border-cyan-400 border-t-transparent" />
      {message}
    </div>
  );
}

export function ErrorBanner({ error, onRetry }: { error: string; onRetry?: () => void }) {
  return (
    <div className="flex items-center justify-between rounded-xl border border-rose-500/30 bg-rose-950/30 px-4 py-3 text-sm text-rose-200">
      <div className="flex items-center gap-2.5">
        <XCircle className="h-4 w-4 shrink-0 text-rose-400" />
        <span>{error}</span>
      </div>
      {onRetry && (
        <button
          onClick={onRetry}
          className="rounded-lg border border-rose-400/30 bg-rose-500/15 px-3 py-1 text-xs font-medium text-rose-100 hover:bg-rose-500/25"
        >
          Retry
        </button>
      )}
    </div>
  );
}

export function EmptyState({ title, subtitle }: { title: string; subtitle: string }) {
  return (
    <div className="flex flex-col items-center justify-center rounded-xl border border-slate-800/80 bg-[#0B1120] px-6 py-12 text-center">
      <Info className="mb-3 h-7 w-7 text-slate-500" />
      <p className="text-sm font-medium text-slate-200">{title}</p>
      <p className="mt-1 max-w-md text-xs text-slate-400">{subtitle}</p>
    </div>
  );
}

export function RiskScorePill({ score }: { score: number }) {
  const color =
    score >= 80
      ? 'text-rose-300 bg-rose-500/15 border-rose-500/30'
      : score >= 55
      ? 'text-amber-300 bg-amber-500/15 border-amber-500/30'
      : score >= 25
      ? 'text-sky-300 bg-sky-500/15 border-sky-500/30'
      : 'text-emerald-300 bg-emerald-500/15 border-emerald-500/30';
  return (
    <span className={`inline-flex min-w-[3.2rem] justify-center rounded border px-2 py-0.5 font-mono text-xs font-semibold tabular-nums ${color}`}>
      {score.toFixed(1)}
    </span>
  );
}

export function StatusIcon({ ok }: { ok: boolean }) {
  return ok ? (
    <CheckCircle2 className="h-4 w-4 text-emerald-400" />
  ) : (
    <AlertTriangle className="h-4 w-4 text-amber-400" />
  );
}

export function ShieldMark() {
  return (
    <div className="flex h-8 w-8 items-center justify-center rounded-lg border border-cyan-400/30 bg-cyan-500/10 text-cyan-300">
      <ShieldAlert className="h-4 w-4" />
    </div>
  );
}
