import React, { useEffect, useState } from 'react';
import {
  Activity,
  Bell,
  Bot,
  FileSearch,
  LayoutDashboard,
  LogOut,
  Menu,
  MessageSquareText,
  Scale,
  ServerCog,
  Shield,
  X,
} from 'lucide-react';
import { api, setAuthToken } from './api/client';
import type { LiveEventPayload, UserProfile } from './types';
import { LoginView } from './components/LoginView';
import { OverviewPage } from './pages/OverviewPage';
import { ConversationsPage } from './pages/ConversationsPage';
import { SafetyIntelligencePage } from './pages/SafetyIntelligencePage';
import { PoliciesPage } from './pages/PoliciesPage';
import { AlertsPage } from './pages/AlertsPage';
import { AgentPerformancePage } from './pages/AgentPerformancePage';
import { AuditExplorerPage } from './pages/AuditExplorerPage';
import { SystemHealthPage } from './pages/SystemHealthPage';

type TabKey =
  | 'overview'
  | 'conversations'
  | 'intelligence'
  | 'policies'
  | 'alerts'
  | 'agents'
  | 'audit'
  | 'health';

const NAV_ITEMS: { key: TabKey; label: string; icon: React.ComponentType<{ className?: string }> }[] = [
  { key: 'overview', label: 'Overview', icon: LayoutDashboard },
  { key: 'conversations', label: 'Conversation Explorer', icon: MessageSquareText },
  { key: 'intelligence', label: 'Safety Intelligence', icon: Activity },
  { key: 'policies', label: 'Policy Management', icon: Scale },
  { key: 'alerts', label: 'Alert Center', icon: Bell },
  { key: 'agents', label: 'Agent Performance', icon: Bot },
  { key: 'audit', label: 'Audit Explorer', icon: FileSearch },
  { key: 'health', label: 'System Health', icon: ServerCog },
];

export default function App() {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [authChecking, setAuthChecking] = useState(true);
  const [activeTab, setActiveTab] = useState<TabKey>('overview');
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [sseConnected, setSseConnected] = useState(false);
  const [liveEvents, setLiveEvents] = useState<LiveEventPayload[]>([]);

  useEffect(() => {
    const token = localStorage.getItem('voxguard_token');
    if (!token) {
      setAuthChecking(false);
      return;
    }
    api
      .me()
      .then((u) => setUser(u))
      .catch(() => setAuthToken(null))
      .finally(() => setAuthChecking(false));
  }, []);

  useEffect(() => {
    if (!user) return;
    const es = new EventSource(api.streamUrl());
    es.addEventListener('connected', () => setSseConnected(true));
    es.addEventListener('conversation_analyzed', (evt) => {
      try {
        const parsed = JSON.parse((evt as MessageEvent).data) as LiveEventPayload;
        setLiveEvents((prev) => [parsed, ...prev].slice(0, 30));
      } catch {
        // ignore parse errors
      }
    });
    es.onerror = () => setSseConnected(false);
    return () => {
      es.close();
      setSseConnected(false);
    };
  }, [user]);

  const handleLogout = () => {
    setAuthToken(null);
    setUser(null);
    setLiveEvents([]);
  };

  if (authChecking) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-[#060A13] text-sm text-slate-400">
        Initializing VoxGuard AI session...
      </div>
    );
  }

  if (!user) {
    return <LoginView onAuthenticated={(u) => setUser(u)} />;
  }

  return (
    <div className="flex min-h-screen bg-[#060A13] text-slate-100">
      {/* Sidebar */}
      <aside
        className={`fixed inset-y-0 left-0 z-40 flex w-64 flex-col border-r border-slate-800/80 bg-[#090F1D] transition-transform lg:static lg:translate-x-0 ${
          sidebarOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <div className="flex items-center justify-between border-b border-slate-800/80 px-5 py-4">
          <div className="flex items-center gap-2.5">
            <div className="flex h-8 w-8 items-center justify-center rounded-lg border border-cyan-500/30 bg-cyan-500/10 text-cyan-300">
              <Shield className="h-4 w-4" />
            </div>
            <div>
              <div className="text-sm font-semibold tracking-tight text-slate-100">VoxGuard AI</div>
              <div className="text-[10px] font-medium text-cyan-400/90">Safety &amp; Invariant Guard</div>
            </div>
          </div>
          <button onClick={() => setSidebarOpen(false)} className="text-slate-400 lg:hidden">
            <X className="h-5 w-5" />
          </button>
        </div>

        <nav className="flex-1 space-y-1 p-3">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            const active = activeTab === item.key;
            return (
              <button
                key={item.key}
                onClick={() => {
                  setActiveTab(item.key);
                  setSidebarOpen(false);
                }}
                className={`flex w-full items-center gap-3 rounded-lg px-3 py-2 text-xs font-medium transition ${
                  active
                    ? 'border border-cyan-500/30 bg-cyan-500/10 text-cyan-200'
                    : 'border border-transparent text-slate-400 hover:bg-slate-800/50 hover:text-slate-200'
                }`}
              >
                <Icon className={`h-4 w-4 ${active ? 'text-cyan-300' : 'text-slate-500'}`} />
                {item.label}
              </button>
            );
          })}
        </nav>

        <div className="border-t border-slate-800/80 p-4">
          <div className="mb-3 flex items-center justify-between text-[11px]">
            <span className="text-slate-400">Live Telemetry</span>
            <span className={`inline-flex items-center gap-1.5 font-medium ${sseConnected ? 'text-emerald-300' : 'text-amber-300'}`}>
              <span className={`h-1.5 w-1.5 rounded-full ${sseConnected ? 'bg-emerald-400' : 'bg-amber-400'}`} />
              {sseConnected ? 'SSE Connected' : 'Reconnecting'}
            </span>
          </div>
          <div className="flex items-center justify-between rounded-lg border border-slate-800 bg-[#0D1528] p-2.5">
            <div className="min-w-0">
              <div className="truncate text-xs font-semibold text-slate-200">{user.displayName}</div>
              <div className="font-mono text-[10px] text-cyan-400">ROLE_{user.role}</div>
            </div>
            <button
              onClick={handleLogout}
              title="Sign Out"
              className="rounded p-1.5 text-slate-400 hover:bg-slate-800 hover:text-rose-300"
            >
              <LogOut className="h-4 w-4" />
            </button>
          </div>
        </div>
      </aside>

      {/* Main Content */}
      <div className="flex flex-1 flex-col min-w-0">
        <header className="flex items-center justify-between border-b border-slate-800/80 bg-[#090F1D]/80 px-4 py-3 backdrop-blur lg:px-8">
          <div className="flex items-center gap-3">
            <button onClick={() => setSidebarOpen(true)} className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-800 lg:hidden">
              <Menu className="h-5 w-5" />
            </button>
            <span className="text-xs font-medium text-slate-400">
              {NAV_ITEMS.find((i) => i.key === activeTab)?.label}
            </span>
          </div>
          <div className="flex items-center gap-3 text-[11px] text-slate-400">
            <span className="hidden sm:inline">FinTech Voice Safety Control Plane</span>
            <span className="rounded border border-slate-800 bg-[#10182B] px-2 py-0.5 font-mono text-cyan-300">
              {user.role}
            </span>
          </div>
        </header>

        <main className="flex-1 p-4 lg:p-8">
          {activeTab === 'overview' && (
            <OverviewPage
              role={user.role}
              liveEvents={liveEvents}
              onNavigateConversations={() => setActiveTab('conversations')}
            />
          )}
          {activeTab === 'conversations' && <ConversationsPage role={user.role} />}
          {activeTab === 'intelligence' && <SafetyIntelligencePage role={user.role} />}
          {activeTab === 'policies' && <PoliciesPage role={user.role} />}
          {activeTab === 'alerts' && <AlertsPage role={user.role} />}
          {activeTab === 'agents' && <AgentPerformancePage />}
          {activeTab === 'audit' && <AuditExplorerPage />}
          {activeTab === 'health' && <SystemHealthPage />}
        </main>
      </div>
    </div>
  );
}
