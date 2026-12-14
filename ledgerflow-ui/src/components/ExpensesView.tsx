import { Check, Plus, Receipt, RefreshCw, X } from 'lucide-react';
import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { ledgerApi } from '../api/client';
import type { AccountResponse, ExpenseResponse, PageResponse, SessionInfo } from '../api/types';
import { formatMoney, formatUtcTimestamp, shortUuid } from '../utils/format';
import { EmptyState, ErrorBanner, StatusBadge, TableSkeleton } from './States';

export function ExpensesView({
  session,
  onUnauthorized,
}: {
  session: SessionInfo;
  onUnauthorized: () => void;
}) {
  const [pageData, setPageData] = useState<PageResponse<ExpenseResponse> | null>(null);
  const [accounts, setAccounts] = useState<AccountResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [actionError, setActionError] = useState<unknown>(null);

  const [showSubmitModal, setShowSubmitModal] = useState(false);
  const [rejectTarget, setRejectTarget] = useState<ExpenseResponse | null>(null);
  const [busyExpenseId, setBusyExpenseId] = useState<string | null>(null);

  const canReview = session.role === 'ADMIN' || session.role === 'MANAGER';

  const loadData = useCallback(
    async (page = 0) => {
      setLoading(true);
      setError(null);
      try {
        const [expensesRes, accountsRes] = await Promise.all([
          ledgerApi.listExpenses(session.accessToken, page, 20, onUnauthorized),
          ledgerApi.listAccounts(session.accessToken, onUnauthorized),
        ]);
        setPageData(expensesRes);
        setAccounts(accountsRes);
      } catch (err) {
        setError(err);
      } finally {
        setLoading(false);
      }
    },
    [session.accessToken, onUnauthorized]
  );

  useEffect(() => {
    void loadData(0);
  }, [loadData]);

  async function handleApprove(expense: ExpenseResponse) {
    setBusyExpenseId(expense.id);
    setActionError(null);
    try {
      await ledgerApi.reviewExpense(
        session.accessToken,
        expense.id,
        { decision: 'APPROVE' },
        onUnauthorized
      );
      await loadData(pageData?.number ?? 0);
    } catch (err) {
      setActionError(err);
    } finally {
      setBusyExpenseId(null);
    }
  }

  const accountNames = new Map(accounts.map((a) => [a.id, a.name]));

  return (
    <>
      {error !== null && <ErrorBanner error={error} onRetry={() => void loadData(0)} />}
      {actionError !== null && (
        <ErrorBanner error={actionError} onDismiss={() => setActionError(null)} />
      )}

      <section className="panel" aria-label="Expenses workflow">
        <div className="panel-header">
          <div>
            <h2 className="section-title">Expense approvals and settlement</h2>
            <p className="section-subtitle">
              Expenses within the tenant auto-approval limit settle immediately; higher amounts wait for manager or admin review.
            </p>
          </div>
          <div className="toolbar-actions">
            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => void loadData(pageData?.number ?? 0)}
              disabled={loading}
            >
              <RefreshCw size={15} strokeWidth={1.5} />
              Refresh
            </button>
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => setShowSubmitModal(true)}
              disabled={accounts.length < 2}
            >
              <Plus size={15} strokeWidth={1.5} />
              Submit expense
            </button>
          </div>
        </div>

        {loading ? (
          <TableSkeleton rows={5} />
        ) : !pageData || pageData.content.length === 0 ? (
          <EmptyState
            icon={<Receipt size={28} strokeWidth={1.5} />}
            title="No expenses submitted"
            description="Submit an expense from a funded department budget or wallet to a vendor clearing account."
            actionLabel={accounts.length >= 2 ? 'Submit expense' : undefined}
            onAction={accounts.length >= 2 ? () => setShowSubmitModal(true) : undefined}
          />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Created</th>
                  <th>Category and description</th>
                  <th>Source account</th>
                  <th className="align-right">Amount</th>
                  <th>Status</th>
                  <th>Tx group</th>
                  {canReview && <th className="align-right">Review</th>}
                </tr>
              </thead>
              <tbody>
                {pageData.content.map((exp) => (
                  <tr key={exp.id}>
                    <td className="tabular" style={{ fontSize: 12 }}>
                      {formatUtcTimestamp(exp.createdAt)}
                    </td>
                    <td>
                      <div style={{ fontWeight: 500 }}>{exp.description}</div>
                      <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                        {exp.category}
                        {exp.rejectionReason ? ` | Rejected: ${exp.rejectionReason}` : ''}
                      </div>
                    </td>
                    <td>{accountNames.get(exp.sourceAccountId) ?? shortUuid(exp.sourceAccountId)}</td>
                    <td className="align-right tabular" style={{ fontWeight: 600 }}>
                      {formatMoney(exp.amount, exp.currency)}
                    </td>
                    <td>
                      <StatusBadge value={exp.status} />
                    </td>
                    <td className="tabular" style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                      {shortUuid(exp.transactionGroupId)}
                    </td>
                    {canReview && (
                      <td className="align-right">
                        {exp.status === 'PENDING_APPROVAL' ? (
                          <div className="toolbar-actions" style={{ justifyContent: 'flex-end' }}>
                            <button
                              type="button"
                              className="btn btn-primary btn-sm"
                              disabled={busyExpenseId === exp.id}
                              onClick={() => void handleApprove(exp)}
                            >
                              <Check size={13} strokeWidth={1.5} />
                              Approve
                            </button>
                            <button
                              type="button"
                              className="btn btn-danger btn-sm"
                              disabled={busyExpenseId === exp.id}
                              onClick={() => setRejectTarget(exp)}
                            >
                              <X size={13} strokeWidth={1.5} />
                              Reject
                            </button>
                          </div>
                        ) : (
                          <span style={{ fontSize: 12, color: 'var(--text-muted)' }}>Reviewed</span>
                        )}
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {pageData && pageData.totalPages > 1 && (
          <div className="pagination-bar">
            <span>
              Page {pageData.number + 1} of {pageData.totalPages} ({pageData.totalElements} expenses)
            </span>
            <div className="toolbar-actions">
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                disabled={pageData.number === 0 || loading}
                onClick={() => void loadData(pageData.number - 1)}
              >
                Previous
              </button>
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                disabled={pageData.number + 1 >= pageData.totalPages || loading}
                onClick={() => void loadData(pageData.number + 1)}
              >
                Next
              </button>
            </div>
          </div>
        )}
      </section>

      {showSubmitModal && (
        <SubmitExpenseModal
          session={session}
          accounts={accounts}
          onUnauthorized={onUnauthorized}
          onClose={() => setShowSubmitModal(false)}
          onSubmitted={() => {
            setShowSubmitModal(false);
            void loadData(0);
          }}
        />
      )}

      {rejectTarget && (
        <RejectExpenseModal
          session={session}
          expense={rejectTarget}
          onUnauthorized={onUnauthorized}
          onClose={() => setRejectTarget(null)}
          onRejected={() => {
            setRejectTarget(null);
            void loadData(pageData?.number ?? 0);
          }}
        />
      )}
    </>
  );
}

function SubmitExpenseModal({
  session,
  accounts,
  onUnauthorized,
  onClose,
  onSubmitted,
}: {
  session: SessionInfo;
  accounts: AccountResponse[];
  onUnauthorized: () => void;
  onClose: () => void;
  onSubmitted: () => void;
}) {
  const selectable = accounts.filter((a) => a.accountType !== 'EXTERNAL_FUNDING');
  const clearingDefault =
    selectable.find((a) => a.accountType === 'VENDOR_CLEARING')?.id ?? selectable[1]?.id ?? selectable[0]?.id ?? '';
  const [sourceAccountId, setSourceAccountId] = useState(selectable[0]?.id ?? '');
  const [clearingAccountId, setClearingAccountId] = useState(clearingDefault);
  const [amount, setAmount] = useState('500.00');
  const [category, setCategory] = useState('INFRA');
  const [description, setDescription] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);

  const sourceAcc = accounts.find((a) => a.id === sourceAccountId);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await ledgerApi.submitExpense(
        session.accessToken,
        {
          sourceAccountId,
          clearingAccountId,
          amount: Number(amount),
          currency: sourceAcc?.currency ?? 'USD',
          category: category.trim(),
          description: description.trim(),
        },
        onUnauthorized
      );
      onSubmitted();
    } catch (err) {
      setError(err);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="submit-exp-title">
      <div className="modal-dialog">
        <div className="modal-header">
          <h3 id="submit-exp-title" className="section-title">
            Submit expense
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
                <label htmlFor="exp-source">Source account</label>
                <select
                  id="exp-source"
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
                <label htmlFor="exp-clearing">Clearing account</label>
                <select
                  id="exp-clearing"
                  value={clearingAccountId}
                  onChange={(e) => setClearingAccountId(e.target.value)}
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
                <label htmlFor="exp-amount">Amount ({sourceAcc?.currency ?? 'USD'})</label>
                <input
                  id="exp-amount"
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
                <label htmlFor="exp-cat">Category</label>
                <input
                  id="exp-cat"
                  required
                  value={category}
                  onChange={(e) => setCategory(e.target.value)}
                  placeholder="INFRA"
                />
              </div>
            </div>
            <div className="field">
              <label htmlFor="exp-desc">Description</label>
              <textarea
                id="exp-desc"
                required
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Cloud compute usage"
              />
            </div>
          </div>
          <div className="modal-footer">
            <button type="button" className="btn btn-secondary" onClick={onClose}>
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              {submitting ? 'Submitting...' : 'Submit expense'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

function RejectExpenseModal({
  session,
  expense,
  onUnauthorized,
  onClose,
  onRejected,
}: {
  session: SessionInfo;
  expense: ExpenseResponse;
  onUnauthorized: () => void;
  onClose: () => void;
  onRejected: () => void;
}) {
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await ledgerApi.reviewExpense(
        session.accessToken,
        expense.id,
        { decision: 'REJECT', reason: reason.trim() },
        onUnauthorized
      );
      onRejected();
    } catch (err) {
      setError(err);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="rej-title">
      <div className="modal-dialog">
        <div className="modal-header">
          <h3 id="rej-title" className="section-title">
            Reject expense ({formatMoney(expense.amount, expense.currency)})
          </h3>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onClose} aria-label="Close">
            <X size={14} strokeWidth={1.5} />
          </button>
        </div>
        <form onSubmit={handleSubmit}>
          <div className="modal-body">
            {error !== null && <ErrorBanner error={error} onDismiss={() => setError(null)} />}
            <div className="field">
              <label htmlFor="rej-reason">Rejection reason</label>
              <textarea
                id="rej-reason"
                required
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                placeholder="Missing vendor invoice reference"
              />
            </div>
          </div>
          <div className="modal-footer">
            <button type="button" className="btn btn-secondary" onClick={onClose}>
              Cancel
            </button>
            <button type="submit" className="btn btn-danger" disabled={submitting}>
              {submitting ? 'Rejecting...' : 'Reject expense'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
