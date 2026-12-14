import { Plus, RefreshCw, Users, X } from 'lucide-react';
import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { ledgerApi } from '../api/client';
import type { Role, SessionInfo, UserResponse } from '../api/types';
import { EmptyState, ErrorBanner, StatusBadge, TableSkeleton } from './States';

export function TeamView({
  session,
  onUnauthorized,
}: {
  session: SessionInfo;
  onUnauthorized: () => void;
}) {
  const [users, setUsers] = useState<UserResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [showInviteModal, setShowInviteModal] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);

  const isAdmin = session.role === 'ADMIN';

  const loadUsers = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await ledgerApi.listUsers(session.accessToken, onUnauthorized);
      setUsers(data);
    } catch (err) {
      setError(err);
    } finally {
      setLoading(false);
    }
  }, [session.accessToken, onUnauthorized]);

  useEffect(() => {
    void loadUsers();
  }, [loadUsers]);

  return (
    <>
      {error !== null && <ErrorBanner error={error} onRetry={loadUsers} />}

      {notice && (
        <div
          className="panel"
          style={{
            padding: '12px 16px',
            backgroundColor: 'var(--brand-tint)',
            borderColor: '#99f6e4',
            color: 'var(--brand-hover)',
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
          }}
        >
          <span style={{ fontSize: 13, fontWeight: 500 }}>{notice}</span>
          <button type="button" className="btn btn-secondary btn-sm" onClick={() => setNotice(null)}>
            Dismiss
          </button>
        </div>
      )}

      <section className="panel" aria-label="Organization members">
        <div className="panel-header">
          <div>
            <h2 className="section-title">Team and RBAC roles</h2>
            <p className="section-subtitle">
              Inviting a user provisions their tenant-scoped credentials and personal wallet account.
            </p>
          </div>
          <div className="toolbar-actions">
            <button type="button" className="btn btn-secondary" onClick={loadUsers} disabled={loading}>
              <RefreshCw size={15} strokeWidth={1.5} />
              Refresh
            </button>
            {isAdmin && (
              <button
                type="button"
                className="btn btn-primary"
                onClick={() => setShowInviteModal(true)}
              >
                <Plus size={15} strokeWidth={1.5} />
                Invite user
              </button>
            )}
          </div>
        </div>

        {loading ? (
          <TableSkeleton rows={4} />
        ) : users.length === 0 ? (
          <EmptyState
            icon={<Users size={28} strokeWidth={1.5} />}
            title="No users in tenant"
            description="Invite managers or members to submit and review expenses."
            actionLabel={isAdmin ? 'Invite user' : undefined}
            onAction={isAdmin ? () => setShowInviteModal(true) : undefined}
          />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Full name</th>
                  <th>Email</th>
                  <th>Role</th>
                  <th>Status</th>
                  <th>User ID</th>
                </tr>
              </thead>
              <tbody>
                {users.map((user) => (
                  <tr key={user.id}>
                    <td style={{ fontWeight: 500 }}>{user.fullName}</td>
                    <td>{user.email}</td>
                    <td>
                      <StatusBadge value={user.role} />
                    </td>
                    <td>
                      <StatusBadge value={user.active ? 'ACTIVE' : 'CLOSED'} />
                    </td>
                    <td className="tabular" style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                      {user.id}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {showInviteModal && (
        <InviteUserModal
          session={session}
          onUnauthorized={onUnauthorized}
          onClose={() => setShowInviteModal(false)}
          onInvited={(user) => {
            setShowInviteModal(false);
            setNotice(
              `Provisioned ${user.email} (${user.role}) with wallet ${user.walletAccountId ?? '-'}.`
            );
            void loadUsers();
          }}
        />
      )}
    </>
  );
}

function InviteUserModal({
  session,
  onUnauthorized,
  onClose,
  onInvited,
}: {
  session: SessionInfo;
  onUnauthorized: () => void;
  onClose: () => void;
  onInvited: (user: UserResponse) => void;
}) {
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [role, setRole] = useState<Role>('MEMBER');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      const created = await ledgerApi.createUser(
        session.accessToken,
        {
          fullName: fullName.trim(),
          email: email.trim(),
          password,
          role,
        },
        onUnauthorized
      );
      onInvited(created);
    } catch (err) {
      setError(err);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="invite-title">
      <div className="modal-dialog">
        <div className="modal-header">
          <h3 id="invite-title" className="section-title">
            Invite organization member
          </h3>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onClose} aria-label="Close">
            <X size={14} strokeWidth={1.5} />
          </button>
        </div>
        <form onSubmit={handleSubmit}>
          <div className="modal-body">
            {error !== null && <ErrorBanner error={error} onDismiss={() => setError(null)} />}
            <div className="field">
              <label htmlFor="usr-name">Full name</label>
              <input
                id="usr-name"
                required
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                placeholder="Maya Patel"
              />
            </div>
            <div className="field">
              <label htmlFor="usr-email">Email</label>
              <input
                id="usr-email"
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="maya@northwind.test"
              />
            </div>
            <div className="form-grid">
              <div className="field">
                <label htmlFor="usr-role">Role</label>
                <select id="usr-role" value={role} onChange={(e) => setRole(e.target.value as Role)}>
                  <option value="MEMBER">MEMBER</option>
                  <option value="MANAGER">MANAGER</option>
                  <option value="ADMIN">ADMIN</option>
                </select>
              </div>
              <div className="field">
                <label htmlFor="usr-pass">Initial password</label>
                <input
                  id="usr-pass"
                  type="password"
                  required
                  minLength={8}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                />
              </div>
            </div>
          </div>
          <div className="modal-footer">
            <button type="button" className="btn btn-secondary" onClick={onClose}>
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              {submitting ? 'Provisioning...' : 'Invite user'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
