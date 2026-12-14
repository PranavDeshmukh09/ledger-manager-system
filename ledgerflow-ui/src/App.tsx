import {
  CalendarClock,
  Landmark,
  LogOut,
  Receipt,
  ShieldCheck,
  Users,
  Wallet,
} from 'lucide-react';
import { useCallback, useState } from 'react';
import type { SessionInfo } from './api/types';
import { AccountsView } from './components/AccountsView';
import { AuditView } from './components/AuditView';
import { AuthScreen } from './components/AuthScreen';
import { ExpensesView } from './components/ExpensesView';
import { StatusBadge } from './components/States';
import { SubscriptionsView } from './components/SubscriptionsView';
import { TeamView } from './components/TeamView';

type TabKey = 'accounts' | 'expenses' | 'subscriptions' | 'team' | 'audit';

const STORAGE_KEY = 'ledgerflow_session_v1';

function loadStoredSession(): SessionInfo | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    return raw ? (JSON.parse(raw) as SessionInfo) : null;
  } catch {
    return null;
  }
}

export function App() {
  const [session, setSession] = useState<SessionInfo | null>(() => loadStoredSession());
  const [activeTab, setActiveTab] = useState<TabKey>('accounts');

  const handleAuthenticated = useCallback((nextSession: SessionInfo) => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(nextSession));
    setSession(nextSession);
    setActiveTab('accounts');
  }, []);

  const handleSignOut = useCallback(() => {
    localStorage.removeItem(STORAGE_KEY);
    setSession(null);
  }, []);

  if (!session) {
    return <AuthScreen onAuthenticated={handleAuthenticated} />;
  }

  const isPrivileged = session.role === 'ADMIN' || session.role === 'MANAGER';

  const navItems: Array<{ key: TabKey; label: string; visible: boolean; icon: React.ReactNode }> = [
    {
      key: 'accounts',
      label: 'Accounts and ledger',
      visible: true,
      icon: <Wallet size={16} strokeWidth={1.5} />,
    },
    {
      key: 'expenses',
      label: 'Expenses',
      visible: true,
      icon: <Receipt size={16} strokeWidth={1.5} />,
    },
    {
      key: 'subscriptions',
      label: 'Subscriptions',
      visible: true,
      icon: <CalendarClock size={16} strokeWidth={1.5} />,
    },
    {
      key: 'team',
      label: 'Team and RBAC',
      visible: isPrivileged,
      icon: <Users size={16} strokeWidth={1.5} />,
    },
    {
      key: 'audit',
      label: 'Audit and reconciliation',
      visible: isPrivileged,
      icon: <ShieldCheck size={16} strokeWidth={1.5} />,
    },
  ];

  const titles: Record<TabKey, string> = {
    accounts: 'Accounts and ledger',
    expenses: 'Expense approvals',
    subscriptions: 'Recurring subscriptions',
    team: 'Team and RBAC',
    audit: 'Audit trail and reconciliation',
  };

  return (
    <div className="app-shell">
      <aside className="sidebar" aria-label="Workspace navigation">
        <div className="brand-mark">
          <Landmark size={18} strokeWidth={1.5} color="#0f766e" />
          <span className="brand-name">Ledger Manager System</span>
          <span className="brand-env">LOCAL</span>
        </div>

        <nav className="nav-list">
          {navItems
            .filter((item) => item.visible)
            .map((item) => (
              <button
                key={item.key}
                type="button"
                className={`nav-item ${activeTab === item.key ? 'active' : ''}`}
                onClick={() => setActiveTab(item.key)}
                aria-current={activeTab === item.key ? 'page' : undefined}
              >
                {item.icon}
                <span>{item.label}</span>
              </button>
            ))}
        </nav>

        <div className="sidebar-footer">
          <div className="session-meta">
            <span className="session-email">{session.email}</span>
            <span className="session-tenant tabular">Tenant: {session.tenantSlug}</span>
          </div>
          <button type="button" className="btn btn-secondary btn-sm" onClick={handleSignOut}>
            <LogOut size={14} strokeWidth={1.5} />
            Sign out
          </button>
        </div>
      </aside>

      <div className="main-area">
        <header className="topbar">
          <h1 className="page-title">{titles[activeTab]}</h1>
          <div className="topbar-right">
            <StatusBadge value={session.role} />
            <a
              href="http://localhost:8080/swagger-ui.html"
              target="_blank"
              rel="noreferrer"
              className="btn btn-secondary btn-sm"
              style={{ textDecoration: 'none' }}
            >
              Swagger UI
            </a>
          </div>
        </header>

        <main className="content-area">
          {activeTab === 'accounts' && (
            <AccountsView session={session} onUnauthorized={handleSignOut} />
          )}
          {activeTab === 'expenses' && (
            <ExpensesView session={session} onUnauthorized={handleSignOut} />
          )}
          {activeTab === 'subscriptions' && (
            <SubscriptionsView session={session} onUnauthorized={handleSignOut} />
          )}
          {activeTab === 'team' && isPrivileged && (
            <TeamView session={session} onUnauthorized={handleSignOut} />
          )}
          {activeTab === 'audit' && isPrivileged && (
            <AuditView session={session} onUnauthorized={handleSignOut} />
          )}
        </main>
      </div>
    </div>
  );
}

export default App;
