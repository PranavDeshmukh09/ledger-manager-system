import { CalendarClock, Plus, RefreshCw, X } from 'lucide-react';
import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { ledgerApi } from '../api/client';
import type {
  AccountResponse,
  BillingCycle,
  PlanResponse,
  SessionInfo,
  SubscriptionResponse,
} from '../api/types';
import { formatMoney, formatUtcTimestamp, shortUuid } from '../utils/format';
import { EmptyState, ErrorBanner, StatusBadge, TableSkeleton } from './States';

export function SubscriptionsView({
  session,
  onUnauthorized,
}: {
  session: SessionInfo;
  onUnauthorized: () => void;
}) {
  const [plans, setPlans] = useState<PlanResponse[]>([]);
  const [subscriptions, setSubscriptions] = useState<SubscriptionResponse[]>([]);
  const [accounts, setAccounts] = useState<AccountResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [actionError, setActionError] = useState<unknown>(null);

  const [showPlanModal, setShowPlanModal] = useState(false);
  const [showSubModal, setShowSubModal] = useState(false);
  const [cancellingId, setCancellingId] = useState<string | null>(null);

  const canManage = session.role === 'ADMIN' || session.role === 'MANAGER';

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [plansRes, subsRes, accountsRes] = await Promise.all([
        ledgerApi.listPlans(session.accessToken, onUnauthorized),
        ledgerApi.listSubscriptions(session.accessToken, onUnauthorized),
        ledgerApi.listAccounts(session.accessToken, onUnauthorized),
      ]);
      setPlans(plansRes);
      setSubscriptions(subsRes);
      setAccounts(accountsRes);
    } catch (err) {
      setError(err);
    } finally {
      setLoading(false);
    }
  }, [session.accessToken, onUnauthorized]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  async function handleCancel(subscriptionId: string) {
    setCancellingId(subscriptionId);
    setActionError(null);
    try {
      await ledgerApi.cancelSubscription(session.accessToken, subscriptionId, onUnauthorized);
      await loadData();
    } catch (err) {
      setActionError(err);
    } finally {
      setCancellingId(null);
    }
  }

  const planMap = new Map(plans.map((p) => [p.id, p]));
  const accountMap = new Map(accounts.map((a) => [a.id, a.name]));

  return (
    <>
      {error !== null && <ErrorBanner error={error} onRetry={loadData} />}
      {actionError !== null && (
        <ErrorBanner error={actionError} onDismiss={() => setActionError(null)} />
      )}

      <section className="panel" aria-label="Subscription plans">
        <div className="panel-header">
          <div>
            <h2 className="section-title">Subscription plans</h2>
            <p className="section-subtitle">
              Recurring billing schedules processed hourly under ShedLock distributed coordination.
            </p>
          </div>
          <div className="toolbar-actions">
            <button type="button" className="btn btn-secondary" onClick={loadData} disabled={loading}>
              <RefreshCw size={15} strokeWidth={1.5} />
              Refresh
            </button>
            {canManage && (
              <button
                type="button"
                className="btn btn-primary"
                onClick={() => setShowPlanModal(true)}
              >
                <Plus size={15} strokeWidth={1.5} />
                Create plan
              </button>
            )}
          </div>
        </div>

        {loading ? (
          <TableSkeleton rows={3} />
        ) : plans.length === 0 ? (
          <EmptyState
            icon={<CalendarClock size={28} strokeWidth={1.5} />}
            title="No subscription plans"
            description="Create a monthly or annual billing plan before enrolling subscriber accounts."
            actionLabel={canManage ? 'Create plan' : undefined}
            onAction={canManage ? () => setShowPlanModal(true) : undefined}
          />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Plan name</th>
                  <th>Cycle</th>
                  <th className="align-right">Amount</th>
                  <th>Status</th>
                  <th>Created</th>
                </tr>
              </thead>
              <tbody>
                {plans.map((plan) => (
                  <tr key={plan.id}>
                    <td style={{ fontWeight: 500 }}>{plan.name}</td>
                    <td>{plan.billingCycle}</td>
                    <td className="align-right tabular" style={{ fontWeight: 600 }}>
                      {formatMoney(plan.amount, plan.currency)}
                    </td>
                    <td>
                      <StatusBadge value={plan.active ? 'ACTIVE' : 'CLOSED'} />
                    </td>
                    <td className="tabular" style={{ fontSize: 12 }}>
                      {formatUtcTimestamp(plan.createdAt)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section className="panel" aria-label="Active subscriptions">
        <div className="panel-header">
          <div>
            <h2 className="section-title">Subscriber enrollments</h2>
            <p className="section-subtitle">
              Idempotent transfers from subscriber accounts to revenue accounts using billing-cycle keys.
            </p>
          </div>
          {canManage && (
            <button
              type="button"
              className="btn btn-primary"
              disabled={plans.length === 0 || accounts.length < 2}
              onClick={() => setShowSubModal(true)}
            >
              <Plus size={15} strokeWidth={1.5} />
              Enroll subscription
            </button>
          )}
        </div>

        {loading ? (
          <TableSkeleton rows={4} />
        ) : subscriptions.length === 0 ? (
          <EmptyState
            icon={<CalendarClock size={28} strokeWidth={1.5} />}
            title="No active subscriptions"
            description="Enroll a subscriber account and revenue account into an existing plan."
            actionLabel={canManage && plans.length > 0 && accounts.length >= 2 ? 'Enroll subscription' : undefined}
            onAction={canManage && plans.length > 0 && accounts.length >= 2 ? () => setShowSubModal(true) : undefined}
          />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Plan</th>
                  <th>Subscriber account</th>
                  <th>Revenue account</th>
                  <th>Next billing date</th>
                  <th>Last billed</th>
                  <th>Status</th>
                  {canManage && <th className="align-right">Action</th>}
                </tr>
              </thead>
              <tbody>
                {subscriptions.map((sub) => {
                  const plan = planMap.get(sub.planId);
                  return (
                    <tr key={sub.id}>
                      <td>
                        <div style={{ fontWeight: 500 }}>{plan?.name ?? shortUuid(sub.planId)}</div>
                        {plan && (
                          <div className="tabular" style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                            {formatMoney(plan.amount, plan.currency)} / {plan.billingCycle}
                          </div>
                        )}
                      </td>
                      <td>{accountMap.get(sub.subscriberAccountId) ?? shortUuid(sub.subscriberAccountId)}</td>
                      <td>{accountMap.get(sub.revenueAccountId) ?? shortUuid(sub.revenueAccountId)}</td>
                      <td className="tabular">{sub.nextBillingDate}</td>
                      <td className="tabular" style={{ fontSize: 12 }}>
                        {formatUtcTimestamp(sub.lastBilledAt)}
                      </td>
                      <td>
                        <StatusBadge value={sub.status} />
                      </td>
                      {canManage && (
                        <td className="align-right">
                          {sub.status !== 'CANCELLED' ? (
                            <button
                              type="button"
                              className="btn btn-danger btn-sm"
                              disabled={cancellingId === sub.id}
                              onClick={() => void handleCancel(sub.id)}
                            >
                              Cancel
                            </button>
                          ) : (
                            <span style={{ fontSize: 12, color: 'var(--text-muted)' }}>Cancelled</span>
                          )}
                        </td>
                      )}
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {showPlanModal && (
        <CreatePlanModal
          session={session}
          onUnauthorized={onUnauthorized}
          onClose={() => setShowPlanModal(false)}
          onCreated={() => {
            setShowPlanModal(false);
            void loadData();
          }}
        />
      )}

      {showSubModal && (
        <CreateSubscriptionModal
          session={session}
          plans={plans}
          accounts={accounts}
          onUnauthorized={onUnauthorized}
          onClose={() => setShowSubModal(false)}
          onCreated={() => {
            setShowSubModal(false);
            void loadData();
          }}
        />
      )}
    </>
  );
}

function CreatePlanModal({
  session,
  onUnauthorized,
  onClose,
  onCreated,
}: {
  session: SessionInfo;
  onUnauthorized: () => void;
  onClose: () => void;
  onCreated: () => void;
}) {
  const [name, setName] = useState('');
  const [amount, setAmount] = useState('199.00');
  const [currency, setCurrency] = useState('USD');
  const [billingCycle, setBillingCycle] = useState<BillingCycle>('MONTHLY');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await ledgerApi.createPlan(
        session.accessToken,
        {
          name: name.trim(),
          amount: Number(amount),
          currency,
          billingCycle,
        },
        onUnauthorized
      );
      onCreated();
    } catch (err) {
      setError(err);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="plan-title">
      <div className="modal-dialog">
        <div className="modal-header">
          <h3 id="plan-title" className="section-title">
            Create subscription plan
          </h3>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onClose} aria-label="Close">
            <X size={14} strokeWidth={1.5} />
          </button>
        </div>
        <form onSubmit={handleSubmit}>
          <div className="modal-body">
            {error !== null && <ErrorBanner error={error} onDismiss={() => setError(null)} />}
            <div className="field">
              <label htmlFor="plan-name">Plan name</label>
              <input
                id="plan-name"
                required
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="Enterprise Seat Monthly"
              />
            </div>
            <div className="form-grid">
              <div className="field">
                <label htmlFor="plan-amount">Amount</label>
                <input
                  id="plan-amount"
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
                <label htmlFor="plan-currency">Currency</label>
                <select id="plan-currency" value={currency} onChange={(e) => setCurrency(e.target.value)}>
                  <option value="USD">USD</option>
                  <option value="INR">INR</option>
                </select>
              </div>
            </div>
            <div className="field">
              <label htmlFor="plan-cycle">Billing cycle</label>
              <select
                id="plan-cycle"
                value={billingCycle}
                onChange={(e) => setBillingCycle(e.target.value as BillingCycle)}
              >
                <option value="MONTHLY">MONTHLY</option>
                <option value="ANNUAL">ANNUAL</option>
              </select>
            </div>
          </div>
          <div className="modal-footer">
            <button type="button" className="btn btn-secondary" onClick={onClose}>
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              {submitting ? 'Creating...' : 'Create plan'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

function CreateSubscriptionModal({
  session,
  plans,
  accounts,
  onUnauthorized,
  onClose,
  onCreated,
}: {
  session: SessionInfo;
  plans: PlanResponse[];
  accounts: AccountResponse[];
  onUnauthorized: () => void;
  onClose: () => void;
  onCreated: () => void;
}) {
  const selectable = accounts.filter((a) => a.accountType !== 'EXTERNAL_FUNDING');
  const [planId, setPlanId] = useState(plans[0]?.id ?? '');
  const [subscriberAccountId, setSubscriberAccountId] = useState(selectable[0]?.id ?? '');
  const [revenueAccountId, setRevenueAccountId] = useState(
    selectable.find((a) => a.accountType === 'REVENUE')?.id ?? selectable[1]?.id ?? selectable[0]?.id ?? ''
  );
  const [startDate, setStartDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await ledgerApi.createSubscription(
        session.accessToken,
        {
          planId,
          subscriberAccountId,
          revenueAccountId,
          startDate,
        },
        onUnauthorized
      );
      onCreated();
    } catch (err) {
      setError(err);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="sub-title">
      <div className="modal-dialog">
        <div className="modal-header">
          <h3 id="sub-title" className="section-title">
            Enroll subscription
          </h3>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onClose} aria-label="Close">
            <X size={14} strokeWidth={1.5} />
          </button>
        </div>
        <form onSubmit={handleSubmit}>
          <div className="modal-body">
            {error !== null && <ErrorBanner error={error} onDismiss={() => setError(null)} />}
            <div className="field">
              <label htmlFor="sub-plan">Subscription plan</label>
              <select id="sub-plan" value={planId} onChange={(e) => setPlanId(e.target.value)}>
                {plans.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name} ({formatMoney(p.amount, p.currency)} / {p.billingCycle})
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor="sub-subscriber">Subscriber account</label>
              <select
                id="sub-subscriber"
                value={subscriberAccountId}
                onChange={(e) => setSubscriberAccountId(e.target.value)}
              >
                {selectable.map((a) => (
                  <option key={a.id} value={a.id}>
                    {a.name} ({a.currency})
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor="sub-revenue">Revenue account</label>
              <select
                id="sub-revenue"
                value={revenueAccountId}
                onChange={(e) => setRevenueAccountId(e.target.value)}
              >
                {selectable.map((a) => (
                  <option key={a.id} value={a.id}>
                    {a.name} ({a.currency})
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor="sub-start">First billing date</label>
              <input
                id="sub-start"
                type="date"
                required
                className="tabular"
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
              />
            </div>
          </div>
          <div className="modal-footer">
            <button type="button" className="btn btn-secondary" onClick={onClose}>
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              {submitting ? 'Enrolling...' : 'Enroll subscription'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
