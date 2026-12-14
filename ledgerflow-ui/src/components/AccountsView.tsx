import { ArrowLeftRight, ArrowDownToLine, FileText, Plus, RefreshCw, Wallet, X } from 'lucide-react';
import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react';
import { ledgerApi } from '../api/client';
import type {
  AccountResponse,
  AccountType,
  LedgerEntryResponse,
  PageResponse,
  SessionInfo,
} from '../api/types';
import { formatMoney, formatUtcTimestamp, shortUuid } from '../utils/format';
import { EmptyState, ErrorBanner, StatusBadge, TableSkeleton } from './States';

export function AccountsView({
  session,
  onUnauthorized,
}: {
  session: SessionInfo;
  onUnauthorized: () => void;
}) {
  const [accounts, setAccounts] = useState<AccountResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);

  const [showCreateModal, setShowCreateModal] = useState(false);
  const [showDepositModal, setShowDepositModal] = useState(false);
  const [showTransferModal, setShowTransferModal] = useState(false);
  const [actionNotice, setActionNotice] = useState<string | null>(null);

  const [selectedAccount, setSelectedAccount] = useState<AccountResponse | null>(null);
  const [entriesPage, setEntriesPage] = useState<PageResponse<LedgerEntryResponse> | null>(null);
  const [entriesLoading, setEntriesLoading] = useState(false);
  const [entriesError, setEntriesError] = useState<unknown>(null);

  const canManageAccounts = session.role === 'ADMIN' || session.role === 'MANAGER';

  const loadAccounts = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await ledgerApi.listAccounts(session.accessToken, onUnauthorized);
      setAccounts(data);
    } catch (err) {
      setError(err);
    } finally {
      setLoading(false);
    }
  }, [session.accessToken, onUnauthorized]);

  useEffect(() => {
    void loadAccounts();
  }, [loadAccounts]);

  const loadEntries = useCallback(
    async (account: AccountResponse, page = 0) => {
      setSelectedAccount(account);
      setEntriesLoading(true);
      setEntriesError(null);
      try {
        const pageData = await ledgerApi.getAccountEntries(
          session.accessToken,
          account.id,
          page,
          15,
          onUnauthorized
        );
        setEntriesPage(pageData);
      } catch (err) {
        setEntriesError(err);
      } finally {
        setEntriesLoading(false);
      }
    },
    [session.accessToken, onUnauthorized]
  );

  const balanceByCurrency = useMemo(() => {
    const totals = new Map<string, number>();
    for (const acc of accounts) {
      if (acc.accountType === 'EXTERNAL_FUNDING') {
        continue;
      }
      const prev = totals.get(acc.currency) ?? 0;
      totals.set(acc.currency, prev + Number(acc.balance));
    }
    return Array.from(totals.entries());
  }, [accounts]);

  const activeCount = useMemo(
    () => accounts.filter((acc) => acc.status === 'ACTIVE').length,
    [accounts]
  );

  return (
    <>
      <div className="metric-strip" aria-label="Account summary metrics">
        <div className="metric-cell">
          <span className="metric-label">Active accounts</span>
          <span className="metric-value tabular">{loading ? '-' : activeCount}</span>
        </div>
        {balanceByCurrency.length > 0 ? (
          balanceByCurrency.map(([cur, total]) => (
            <div className="metric-cell" key={cur}>
              <span className="metric-label">Internal ledger balance ({cur})</span>
              <span className="metric-value tabular">{formatMoney(total, cur)}</span>
            </div>
          ))
        ) : (
          <div className="metric-cell">
            <span className="metric-label">Internal ledger balance</span>
            <span className="metric-value tabular">{loading ? '-' : '0.00'}</span>
          </div>
        )}
        <div className="metric-cell">
          <span className="metric-label">Organization role</span>
          <span className="metric-value">{session.role}</span>
        </div>
      </div>

      {actionNotice && (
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
          <span style={{ fontSize: 13, fontWeight: 500 }}>{actionNotice}</span>
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => setActionNotice(null)}
          >
            Dismiss
          </button>
        </div>
      )}

      {error !== null && <ErrorBanner error={error} onRetry={loadAccounts} />}

      <section className="panel" aria-label="Accounts ledger">
        <div className="panel-header">
          <div>
            <h2 className="section-title">Accounts and wallets</h2>
            <p className="section-subtitle">
              Tenant-scoped balances with double-entry journal verification and optimistic locking.
            </p>
          </div>
          <div className="toolbar-actions">
            <button type="button" className="btn btn-secondary" onClick={loadAccounts} disabled={loading}>
              <RefreshCw size={15} strokeWidth={1.5} />
              Refresh
            </button>
            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => setShowDepositModal(true)}
              disabled={accounts.length === 0}
            >
              <ArrowDownToLine size={15} strokeWidth={1.5} />
              Deposit
            </button>
            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => setShowTransferModal(true)}
              disabled={accounts.length < 2}
            >
              <ArrowLeftRight size={15} strokeWidth={1.5} />
              Transfer
            </button>
            {canManageAccounts && (
              <button
                type="button"
                className="btn btn-primary"
                onClick={() => setShowCreateModal(true)}
              >
                <Plus size={15} strokeWidth={1.5} />
                Create account
              </button>
            )}
          </div>
        </div>

        {loading ? (
          <TableSkeleton rows={5} />
        ) : accounts.length === 0 ? (
          <EmptyState
            icon={<Wallet size={28} strokeWidth={1.5} />}
            title="No accounts found"
            description="Create a department budget, wallet, or clearing account to begin recording double-entry transactions."
            actionLabel={canManageAccounts ? 'Create account' : undefined}
            onAction={canManageAccounts ? () => setShowCreateModal(true) : undefined}
          />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Name</th>
                  <th>Type</th>
                  <th>Currency</th>
                  <th className="align-right">Balance</th>
                  <th className="align-right">Monthly spend cap</th>
                  <th>Status</th>
                  <th className="align-right">Statement</th>
                </tr>
              </thead>
              <tbody>
                {accounts.map((acc) => (
                  <tr key={acc.id}>
                    <td>
                      <div style={{ fontWeight: 500 }}>{acc.name}</div>
                      <div className="tabular" style={{ fontSize: 11, color: 'var(--text-muted)' }}>
                        {acc.id}
                      </div>
                    </td>
                    <td>
                      <StatusBadge value={acc.accountType} />
                    </td>
                    <td className="tabular">{acc.currency}</td>
                    <td className="align-right tabular" style={{ fontWeight: 600 }}>
                      {formatMoney(acc.balance, acc.currency)}
                    </td>
                    <td className="align-right tabular" style={{ color: 'var(--text-secondary)' }}>
                      {acc.monthlySpendCap ? formatMoney(acc.monthlySpendCap, acc.currency) : 'Unbounded'}
                    </td>
                    <td>
                      <StatusBadge value={acc.status} />
                    </td>
                    <td className="align-right">
                      <button
                        type="button"
                        className="btn btn-secondary btn-sm"
                        onClick={() => void loadEntries(acc, 0)}
                      >
                        <FileText size={13} strokeWidth={1.5} />
                        Entries
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {showCreateModal && (
        <CreateAccountModal
          session={session}
          onUnauthorized={onUnauthorized}
          onClose={() => setShowCreateModal(false)}
          onCreated={(created) => {
            setShowCreateModal(false);
            setActionNotice(`Created account "${created.name}" (${created.currency}).`);
            void loadAccounts();
          }}
        />
      )}

      {showDepositModal && (
        <DepositModal
          session={session}
          accounts={accounts}
          onUnauthorized={onUnauthorized}
          onClose={() => setShowDepositModal(false)}
          onCompleted={(tx) => {
            setShowDepositModal(false);
            setActionNotice(
              `Posted deposit ${formatMoney(tx.amount, tx.currency)} (group ${shortUuid(tx.transactionGroupId)}).`
            );
            void loadAccounts();
          }}
        />
      )}

      {showTransferModal && (
        <TransferModal
          session={session}
          accounts={accounts}
          onUnauthorized={onUnauthorized}
          onClose={() => setShowTransferModal(false)}
          onCompleted={(tx) => {
            setShowTransferModal(false);
            setActionNotice(
              `Posted transfer ${formatMoney(tx.amount, tx.currency)} (group ${shortUuid(tx.transactionGroupId)}).`
            );
            void loadAccounts();
          }}
        />
      )}

      {selectedAccount && (
        <div className="drawer-backdrop" role="dialog" aria-modal="true" aria-labelledby="drawer-title">
          <div className="drawer-panel">
            <div className="modal-header">
              <div>
                <h3 id="drawer-title" className="section-title">
                  {selectedAccount.name}
                </h3>
                <p className="section-subtitle tabular">
                  Balance: {formatMoney(selectedAccount.balance, selectedAccount.currency)}
                </p>
              </div>
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={() => setSelectedAccount(null)}
                aria-label="Close statement drawer"
              >
                <X size={15} strokeWidth={1.5} />
              </button>
            </div>

            <div className="drawer-body">
              {entriesError !== null && (
                <div style={{ marginBottom: 16 }}>
                  <ErrorBanner
                    error={entriesError}
                    onRetry={() => void loadEntries(selectedAccount, entriesPage?.number ?? 0)}
                  />
                </div>
              )}

              {entriesLoading ? (
                <TableSkeleton rows={6} />
              ) : !entriesPage || entriesPage.content.length === 0 ? (
                <EmptyState
                  title="No ledger entries yet"
                  description="Deposits, transfers, and settled expenses on this account will appear here."
                />
              ) : (
                <div className="table-wrap">
                  <table>
                    <thead>
                      <tr>
                        <th>Timestamp</th>
                        <th>Type</th>
                        <th className="align-right">Amount</th>
                        <th>Reference</th>
                        <th>Group</th>
                      </tr>
                    </thead>
                    <tbody>
                      {entriesPage.content.map((entry) => (
                        <tr key={entry.id}>
                          <td className="tabular" style={{ fontSize: 12 }}>
                            {formatUtcTimestamp(entry.createdAt)}
                          </td>
                          <td>
                            <StatusBadge value={entry.entryType} />
                          </td>
                          <td className="align-right tabular" style={{ fontWeight: 600 }}>
                            {formatMoney(entry.amount, entry.currency)}
                          </td>
                          <td>{entry.reference || entry.description || '-'}</td>
                          <td className="tabular" style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                            {shortUuid(entry.transactionGroupId)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            {entriesPage && entriesPage.totalPages > 1 && (
              <div className="pagination-bar">
                <span>
                  Page {entriesPage.number + 1} of {entriesPage.totalPages} ({entriesPage.totalElements} entries)
                </span>
                <div className="toolbar-actions">
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    disabled={entriesPage.number === 0 || entriesLoading}
                    onClick={() => void loadEntries(selectedAccount, entriesPage.number - 1)}
                  >
                    Previous
                  </button>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    disabled={entriesPage.number + 1 >= entriesPage.totalPages || entriesLoading}
                    onClick={() => void loadEntries(selectedAccount, entriesPage.number + 1)}
                  >
                    Next
                  </button>
                </div>
              </div>
            )}
          </div>
        </div>
      )}
    </>
  );
}

function CreateAccountModal({
  session,
  onUnauthorized,
  onClose,
  onCreated,
}: {
  session: SessionInfo;
  onUnauthorized: () => void;
  onClose: () => void;
  onCreated: (account: AccountResponse) => void;
}) {
  const [name, setName] = useState('');
  const [accountType, setAccountType] = useState<AccountType>('DEPARTMENT_BUDGET');
  const [currency, setCurrency] = useState('USD');
  const [monthlySpendCap, setMonthlySpendCap] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      const created = await ledgerApi.createAccount(
        session.accessToken,
        {
          name: name.trim(),
          accountType,
          currency,
          monthlySpendCap: monthlySpendCap.trim() ? Number(monthlySpendCap) : undefined,
        },
        onUnauthorized
      );
      onCreated(created);
    } catch (err) {
      setError(err);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="create-acc-title">
      <div className="modal-dialog">
        <div className="modal-header">
          <h3 id="create-acc-title" className="section-title">
            Create ledger account
          </h3>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onClose} aria-label="Close">
            <X size={14} strokeWidth={1.5} />
          </button>
        </div>
        <form onSubmit={handleSubmit}>
          <div className="modal-body">
            {error !== null && <ErrorBanner error={error} onDismiss={() => setError(null)} />}
            <div className="field">
              <label htmlFor="acc-name">Account name</label>
              <input
                id="acc-name"
                required
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="Engineering Budget"
              />
            </div>
            <div className="form-grid">
              <div className="field">
                <label htmlFor="acc-type">Account type</label>
                <select
                  id="acc-type"
                  value={accountType}
                  onChange={(e) => setAccountType(e.target.value as AccountType)}
                >
                  <option value="DEPARTMENT_BUDGET">DEPARTMENT_BUDGET</option>
                  <option value="VENDOR_CLEARING">VENDOR_CLEARING</option>
                  <option value="WALLET">WALLET</option>
                  <option value="REVENUE">REVENUE</option>
                  <option value="TREASURY">TREASURY</option>
                </select>
              </div>
              <div className="field">
                <label htmlFor="acc-currency">Currency</label>
                <select id="acc-currency" value={currency} onChange={(e) => setCurrency(e.target.value)}>
                  <option value="USD">USD</option>
                  <option value="INR">INR</option>
                </select>
              </div>
            </div>
            <div className="field">
              <label htmlFor="acc-cap">Monthly spend cap (optional)</label>
              <input
                id="acc-cap"
                type="number"
                step="0.01"
                min="0.01"
                className="tabular"
                value={monthlySpendCap}
                onChange={(e) => setMonthlySpendCap(e.target.value)}
                placeholder="20000.00"
              />
            </div>
          </div>
          <div className="modal-footer">
            <button type="button" className="btn btn-secondary" onClick={onClose}>
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              {submitting ? 'Creating...' : 'Create account'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

function DepositModal({
  session,
  accounts,
  onUnauthorized,
  onClose,
  onCompleted,
}: {
  session: SessionInfo;
  accounts: AccountResponse[];
  onUnauthorized: () => void;
  onClose: () => void;
  onCompleted: (tx: import('../api/types').TransactionResponse) => void;
}) {
  const selectable = accounts.filter((a) => a.accountType !== 'EXTERNAL_FUNDING');
  const [destinationAccountId, setDestinationAccountId] = useState(selectable[0]?.id ?? '');
  const [amount, setAmount] = useState('1000.00');
  const [reference, setReference] = useState('');
  const [description, setDescription] = useState('');
  const [idempotencyKey, setIdempotencyKey] = useState(() => `dep-${crypto.randomUUID().slice(0, 8)}`);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);

  const selected = accounts.find((a) => a.id === destinationAccountId);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      const tx = await ledgerApi.deposit(
        session.accessToken,
        idempotencyKey,
        {
          destinationAccountId,
          amount: Number(amount),
          currency: selected?.currency ?? 'USD',
          reference: reference.trim() || undefined,
          description: description.trim() || undefined,
        },
        onUnauthorized
      );
      onCompleted(tx);
    } catch (err) {
      setError(err);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="dep-title">
      <div className="modal-dialog">
        <div className="modal-header">
          <h3 id="dep-title" className="section-title">
            Deposit funds
          </h3>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onClose} aria-label="Close">
            <X size={14} strokeWidth={1.5} />
          </button>
        </div>
        <form onSubmit={handleSubmit}>
          <div className="modal-body">
            {error !== null && <ErrorBanner error={error} onDismiss={() => setError(null)} />}
            <div className="field">
              <label htmlFor="dep-dest">Destination account</label>
              <select
                id="dep-dest"
                value={destinationAccountId}
                onChange={(e) => setDestinationAccountId(e.target.value)}
              >
                {selectable.map((acc) => (
                  <option key={acc.id} value={acc.id}>
                    {acc.name} ({acc.currency})
                  </option>
                ))}
              </select>
            </div>
            <div className="form-grid">
              <div className="field">
                <label htmlFor="dep-amount">Amount ({selected?.currency ?? 'USD'})</label>
                <input
                  id="dep-amount"
                  type="number"
                  step="0.01"
                  min="0.01"
                  required
                  className="tabular"
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                />
              </div>
              <div className="field">
                <label htmlFor="dep-ref">Reference</label>
                <input
                  id="dep-ref"
                  value={reference}
                  onChange={(e) => setReference(e.target.value)}
                  placeholder="q4-funding"
                />
              </div>
            </div>
            <div className="field">
              <label htmlFor="dep-desc">Description</label>
              <input
                id="dep-desc"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Quarterly allocation"
              />
            </div>
            <div className="field">
              <label htmlFor="dep-idem">Idempotency-Key</label>
              <div style={{ display: 'flex', gap: 8 }}>
                <input
                  id="dep-idem"
                  required
                  className="tabular"
                  style={{ flex: 1 }}
                  value={idempotencyKey}
                  onChange={(e) => setIdempotencyKey(e.target.value)}
                />
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => setIdempotencyKey(`dep-${crypto.randomUUID().slice(0, 8)}`)}
                >
                  New key
                </button>
              </div>
            </div>
          </div>
          <div className="modal-footer">
            <button type="button" className="btn btn-secondary" onClick={onClose}>
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              {submitting ? 'Posting...' : 'Post deposit'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

function TransferModal({
  session,
  accounts,
  onUnauthorized,
  onClose,
  onCompleted,
}: {
  session: SessionInfo;
  accounts: AccountResponse[];
  onUnauthorized: () => void;
  onClose: () => void;
  onCompleted: (tx: import('../api/types').TransactionResponse) => void;
}) {
  const selectable = accounts.filter((a) => a.accountType !== 'EXTERNAL_FUNDING');
  const [sourceAccountId, setSourceAccountId] = useState(selectable[0]?.id ?? '');
  const [destinationAccountId, setDestinationAccountId] = useState(selectable[1]?.id ?? selectable[0]?.id ?? '');
  const [amount, setAmount] = useState('100.00');
  const [reference, setReference] = useState('');
  const [description, setDescription] = useState('');
  const [idempotencyKey, setIdempotencyKey] = useState(() => `tx-${crypto.randomUUID().slice(0, 8)}`);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);

  const srcAccount = accounts.find((a) => a.id === sourceAccountId);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      const tx = await ledgerApi.transfer(
        session.accessToken,
        idempotencyKey,
        {
          sourceAccountId,
          destinationAccountId,
          amount: Number(amount),
          currency: srcAccount?.currency ?? 'USD',
          reference: reference.trim() || undefined,
          description: description.trim() || undefined,
        },
        onUnauthorized
      );
      onCompleted(tx);
    } catch (err) {
      setError(err);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="tx-title">
      <div className="modal-dialog">
        <div className="modal-header">
          <h3 id="tx-title" className="section-title">
            Internal transfer
          </h3>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onClose} aria-label="Close">
            <X size={14} strokeWidth={1.5} />
          </button>
        </div>
        <form onSubmit={handleSubmit}>
          <div className="modal-body">
            {error !== null && <ErrorBanner error={error} onDismiss={() => setError(null)} />}
            <div className="form-grid">
              <div className="field">
                <label htmlFor="tx-src">Source account</label>
                <select
                  id="tx-src"
                  value={sourceAccountId}
                  onChange={(e) => setSourceAccountId(e.target.value)}
                >
                  {selectable.map((acc) => (
                    <option key={acc.id} value={acc.id}>
                      {acc.name} ({formatMoney(acc.balance, acc.currency)})
                    </option>
                  ))}
                </select>
              </div>
              <div className="field">
                <label htmlFor="tx-dst">Destination account</label>
                <select
                  id="tx-dst"
                  value={destinationAccountId}
                  onChange={(e) => setDestinationAccountId(e.target.value)}
                >
                  {selectable.map((acc) => (
                    <option key={acc.id} value={acc.id}>
                      {acc.name} ({acc.currency})
                    </option>
                  ))}
                </select>
              </div>
            </div>
            <div className="form-grid">
              <div className="field">
                <label htmlFor="tx-amount">Amount ({srcAccount?.currency ?? 'USD'})</label>
                <input
                  id="tx-amount"
                  type="number"
                  step="0.01"
                  min="0.01"
                  required
                  className="tabular"
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                />
              </div>
              <div className="field">
                <label htmlFor="tx-ref">Reference</label>
                <input
                  id="tx-ref"
                  value={reference}
                  onChange={(e) => setReference(e.target.value)}
                  placeholder="internal-rebal"
                />
              </div>
            </div>
            <div className="field">
              <label htmlFor="tx-desc">Description</label>
              <input
                id="tx-desc"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Allocate department funds"
              />
            </div>
            <div className="field">
              <label htmlFor="tx-idem">Idempotency-Key</label>
              <div style={{ display: 'flex', gap: 8 }}>
                <input
                  id="tx-idem"
                  required
                  className="tabular"
                  style={{ flex: 1 }}
                  value={idempotencyKey}
                  onChange={(e) => setIdempotencyKey(e.target.value)}
                />
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => setIdempotencyKey(`tx-${crypto.randomUUID().slice(0, 8)}`)}
                >
                  New key
                </button>
              </div>
            </div>
          </div>
          <div className="modal-footer">
            <button type="button" className="btn btn-secondary" onClick={onClose}>
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              {submitting ? 'Transferring...' : 'Execute transfer'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
