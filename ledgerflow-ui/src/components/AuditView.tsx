import { RefreshCw, ShieldCheck } from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { ledgerApi } from '../api/client';
import type { AuditLogResponse, PageResponse, ReconciliationReport, SessionInfo } from '../api/types';
import { formatMoney, formatUtcTimestamp, shortUuid } from '../utils/format';
import { EmptyState, ErrorBanner, StatusBadge, TableSkeleton } from './States';

export function AuditView({
  session,
  onUnauthorized,
}: {
  session: SessionInfo;
  onUnauthorized: () => void;
}) {
  const [report, setReport] = useState<ReconciliationReport | null>(null);
  const [reconLoading, setReconLoading] = useState(session.role === 'ADMIN');
  const [reconError, setReconError] = useState<unknown>(null);

  const [auditPage, setAuditPage] = useState<PageResponse<AuditLogResponse> | null>(null);
  const [auditLoading, setAuditLoading] = useState(true);
  const [auditError, setAuditError] = useState<unknown>(null);
  const [expandedId, setExpandedId] = useState<string | null>(null);

  const isAdmin = session.role === 'ADMIN';

  const loadReconciliation = useCallback(async () => {
    if (!isAdmin) {
      return;
    }
    setReconLoading(true);
    setReconError(null);
    try {
      const data = await ledgerApi.getReconciliation(session.accessToken, onUnauthorized);
      setReport(data);
    } catch (err) {
      setReconError(err);
    } finally {
      setReconLoading(false);
    }
  }, [isAdmin, session.accessToken, onUnauthorized]);

  const loadAuditLogs = useCallback(
    async (page = 0) => {
      setAuditLoading(true);
      setAuditError(null);
      try {
        const data = await ledgerApi.listAuditLogs(session.accessToken, page, 20, onUnauthorized);
        setAuditPage(data);
      } catch (err) {
        setAuditError(err);
      } finally {
        setAuditLoading(false);
      }
    },
    [session.accessToken, onUnauthorized]
  );

  useEffect(() => {
    void loadReconciliation();
    void loadAuditLogs(0);
  }, [loadReconciliation, loadAuditLogs]);

  return (
    <>
      {isAdmin && (
        <>
          {reconError !== null && <ErrorBanner error={reconError} onRetry={loadReconciliation} />}
          <section className="panel" aria-label="Double-entry reconciliation">
            <div className="panel-header">
              <div>
                <h2 className="section-title">Double-entry reconciliation</h2>
                <p className="section-subtitle">
                  Verifies SUM(CREDIT) equals SUM(DEBIT) across every currency and transaction group.
                </p>
              </div>
              <button
                type="button"
                className="btn btn-secondary"
                onClick={loadReconciliation}
                disabled={reconLoading}
              >
                <RefreshCw size={15} strokeWidth={1.5} />
                Run check
              </button>
            </div>

            {reconLoading ? (
              <TableSkeleton rows={2} />
            ) : report ? (
              <>
                <div className="metric-strip" style={{ border: 'none', borderRadius: 0 }}>
                  <div className="metric-cell">
                    <span className="metric-label">Ledger health</span>
                    <div>
                      <StatusBadge value={report.healthy ? 'HEALTHY' : 'DISCREPANCY'} />
                    </div>
                  </div>
                  <div className="metric-cell">
                    <span className="metric-label">Discrepancy count</span>
                    <span className="metric-value tabular">{report.discrepancyCount}</span>
                  </div>
                  <div className="metric-cell">
                    <span className="metric-label">Verified at</span>
                    <span className="tabular" style={{ fontSize: 13 }}>
                      {formatUtcTimestamp(report.checkedAt)}
                    </span>
                  </div>
                </div>

                {report.currencySummaries.length > 0 && (
                  <div className="table-wrap" style={{ borderTop: '1px solid var(--border-hairline)' }}>
                    <table>
                      <thead>
                        <tr>
                          <th>Currency</th>
                          <th className="align-right">Total debit</th>
                          <th className="align-right">Total credit</th>
                          <th>Status</th>
                        </tr>
                      </thead>
                      <tbody>
                        {report.currencySummaries.map((row) => (
                          <tr key={row.currency}>
                            <td className="tabular" style={{ fontWeight: 600 }}>
                              {row.currency}
                            </td>
                            <td className="align-right tabular">{formatMoney(row.totalDebit, row.currency)}</td>
                            <td className="align-right tabular">{formatMoney(row.totalCredit, row.currency)}</td>
                            <td>
                              <StatusBadge value={row.balanced ? 'HEALTHY' : 'DISCREPANCY'} />
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </>
            ) : null}
          </section>
        </>
      )}

      {auditError !== null && (
        <ErrorBanner error={auditError} onRetry={() => void loadAuditLogs(auditPage?.number ?? 0)} />
      )}

      <section className="panel" aria-label="Immutable audit trail">
        <div className="panel-header">
          <div>
            <h2 className="section-title">Event-driven audit trail</h2>
            <p className="section-subtitle">
              Post-commit domain events delivered via RabbitMQ and persisted to PostgreSQL JSONB.
            </p>
          </div>
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => void loadAuditLogs(auditPage?.number ?? 0)}
            disabled={auditLoading}
          >
            <RefreshCw size={15} strokeWidth={1.5} />
            Refresh
          </button>
        </div>

        {auditLoading ? (
          <TableSkeleton rows={5} />
        ) : !auditPage || auditPage.content.length === 0 ? (
          <EmptyState
            icon={<ShieldCheck size={28} strokeWidth={1.5} />}
            title="No audit records yet"
            description="Completed ledger transactions, reviewed expenses, and billing failures will appear here after commit."
          />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Timestamp</th>
                  <th>Event type</th>
                  <th>Entity</th>
                  <th>Correlation ID</th>
                  <th className="align-right">Payload</th>
                </tr>
              </thead>
              <tbody>
                {auditPage.content.map((entry) => (
                  <tr key={entry.id}>
                    <td className="tabular" style={{ fontSize: 12 }}>
                      {formatUtcTimestamp(entry.createdAt)}
                    </td>
                    <td>
                      <StatusBadge value={entry.eventType} />
                    </td>
                    <td className="tabular" style={{ fontSize: 12 }}>
                      {entry.entityType ?? '-'} ({shortUuid(entry.entityId)})
                    </td>
                    <td className="tabular" style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                      {entry.correlationId ?? '-'}
                    </td>
                    <td className="align-right">
                      <button
                        type="button"
                        className="btn btn-secondary btn-sm"
                        onClick={() => setExpandedId(expandedId === entry.id ? null : entry.id)}
                      >
                        {expandedId === entry.id ? 'Hide JSON' : 'View JSON'}
                      </button>
                      {expandedId === entry.id && (
                        <div style={{ marginTop: 8, textAlign: 'left' }}>
                          <pre className="json-pre">{formatJson(entry.payload)}</pre>
                        </div>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {auditPage && auditPage.totalPages > 1 && (
          <div className="pagination-bar">
            <span>
              Page {auditPage.number + 1} of {auditPage.totalPages} ({auditPage.totalElements} events)
            </span>
            <div className="toolbar-actions">
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                disabled={auditPage.number === 0 || auditLoading}
                onClick={() => void loadAuditLogs(auditPage.number - 1)}
              >
                Previous
              </button>
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                disabled={auditPage.number + 1 >= auditPage.totalPages || auditLoading}
                onClick={() => void loadAuditLogs(auditPage.number + 1)}
              >
                Next
              </button>
            </div>
          </div>
        )}
      </section>
    </>
  );
}

function formatJson(raw: string): string {
  try {
    return JSON.stringify(JSON.parse(raw), null, 2);
  } catch {
    return raw;
  }
}
