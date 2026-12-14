import { Landmark } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { ledgerApi } from '../api/client';
import type { SessionInfo } from '../api/types';
import { ErrorBanner } from './States';

export function AuthScreen({ onAuthenticated }: { onAuthenticated: (session: SessionInfo) => void }) {
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);

  const [tenantSlug, setTenantSlug] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');

  const [tenantName, setTenantName] = useState('');
  const [currency, setCurrency] = useState<'USD' | 'INR'>('USD');
  const [adminFullName, setAdminFullName] = useState('');
  const [autoApprovalLimit, setAutoApprovalLimit] = useState('5000.00');

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      if (mode === 'login') {
        const res = await ledgerApi.login({
          tenantSlug: tenantSlug.trim(),
          email: email.trim(),
          password,
        });
        onAuthenticated({
          accessToken: res.accessToken,
          tenantId: res.tenantId,
          userId: res.userId,
          role: res.role,
          email: email.trim(),
          tenantSlug: tenantSlug.trim(),
        });
      } else {
        const parsedLimit = autoApprovalLimit.trim() ? Number(autoApprovalLimit) : undefined;
        const res = await ledgerApi.registerTenant({
          tenantName: tenantName.trim(),
          slug: tenantSlug.trim(),
          currency,
          adminFullName: adminFullName.trim(),
          adminEmail: email.trim(),
          password,
          autoApprovalLimit: parsedLimit,
        });
        onAuthenticated({
          accessToken: res.accessToken,
          tenantId: res.tenantId,
          userId: res.userId,
          role: res.role,
          email: email.trim(),
          tenantSlug: tenantSlug.trim(),
        });
      }
    } catch (err) {
      setError(err);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="auth-screen">
      <div className="auth-panel">
        <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
          <Landmark size={20} strokeWidth={1.5} color="#0f766e" />
          <span className="brand-name">Ledger Manager System</span>
        </div>

        <div className="auth-tabs" role="tablist" aria-label="Authentication mode">
          <button
            type="button"
            role="tab"
            aria-selected={mode === 'login'}
            className={`auth-tab ${mode === 'login' ? 'active' : ''}`}
            onClick={() => {
              setMode('login');
              setError(null);
            }}
          >
            Sign in
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={mode === 'register'}
            className={`auth-tab ${mode === 'register' ? 'active' : ''}`}
            onClick={() => {
              setMode('register');
              setError(null);
            }}
          >
            Register organization
          </button>
        </div>

        {error !== null && <ErrorBanner error={error} onDismiss={() => setError(null)} />}

        <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
          {mode === 'register' && (
            <>
              <div className="field">
                <label htmlFor="auth-tenant-name">Organization name</label>
                <input
                  id="auth-tenant-name"
                  required
                  value={tenantName}
                  onChange={(e) => setTenantName(e.target.value)}
                  placeholder="Northwind Financial"
                />
              </div>

              <div className="form-grid">
                <div className="field">
                  <label htmlFor="auth-currency">Default currency</label>
                  <select
                    id="auth-currency"
                    value={currency}
                    onChange={(e) => setCurrency(e.target.value as 'USD' | 'INR')}
                  >
                    <option value="USD">USD</option>
                    <option value="INR">INR</option>
                  </select>
                </div>

                <div className="field">
                  <label htmlFor="auth-auto-limit">Auto-approval limit</label>
                  <input
                    id="auth-auto-limit"
                    type="number"
                    step="0.01"
                    min="0"
                    className="tabular"
                    value={autoApprovalLimit}
                    onChange={(e) => setAutoApprovalLimit(e.target.value)}
                  />
                </div>
              </div>

              <div className="field">
                <label htmlFor="auth-admin-name">Administrator full name</label>
                <input
                  id="auth-admin-name"
                  required
                  value={adminFullName}
                  onChange={(e) => setAdminFullName(e.target.value)}
                  placeholder="Priya Nair"
                />
              </div>
            </>
          )}

          <div className="field">
            <label htmlFor="auth-slug">Organization slug</label>
            <input
              id="auth-slug"
              required
              pattern="^[a-z0-9-]+$"
              value={tenantSlug}
              onChange={(e) => setTenantSlug(e.target.value)}
              placeholder="northwind-fin"
            />
            <span className="field-hint">Lowercase letters, digits, and hyphens only.</span>
          </div>

          <div className="field">
            <label htmlFor="auth-email">Email</label>
            <input
              id="auth-email"
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="priya@northwind.test"
            />
          </div>

          <div className="field">
            <label htmlFor="auth-password">Password</label>
            <input
              id="auth-password"
              type="password"
              required
              minLength={mode === 'register' ? 8 : 1}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>

          <button type="submit" className="btn btn-primary" disabled={submitting} style={{ marginTop: 8 }}>
            {submitting
              ? 'Submitting...'
              : mode === 'login'
                ? 'Sign in to workspace'
                : 'Create tenant and sign in'}
          </button>
        </form>
      </div>
    </div>
  );
}
