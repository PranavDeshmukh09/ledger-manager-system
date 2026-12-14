import { AlertCircle, Inbox, RefreshCw } from 'lucide-react';
import type { ReactNode } from 'react';
import { ApiClientError } from '../api/client';

export function ErrorBanner({
  error,
  onRetry,
  onDismiss,
}: {
  error: unknown;
  onRetry?: () => void;
  onDismiss?: () => void;
}) {
  const apiError = error instanceof ApiClientError ? error : null;
  const message =
    error instanceof Error ? error.message : 'An unexpected error occurred while processing the request.';

  return (
    <div className="banner-error" role="alert">
      <div className="banner-content">
        <AlertCircle size={18} strokeWidth={1.5} style={{ flexShrink: 0, marginTop: 2 }} />
        <div>
          <div className="banner-title">
            {apiError?.errorCode ? `Request failed (${apiError.errorCode})` : 'Request failed'}
          </div>
          <div className="banner-detail">{message}</div>
          {apiError?.correlationId && (
            <div className="banner-detail tabular">Correlation ID: {apiError.correlationId}</div>
          )}
        </div>
      </div>
      <div className="toolbar-actions">
        {onRetry && (
          <button type="button" className="btn btn-secondary btn-sm" onClick={onRetry}>
            <RefreshCw size={14} strokeWidth={1.5} />
            Retry
          </button>
        )}
        {onDismiss && (
          <button type="button" className="btn btn-secondary btn-sm" onClick={onDismiss}>
            Dismiss
          </button>
        )}
      </div>
    </div>
  );
}

export function EmptyState({
  icon,
  title,
  description,
  actionLabel,
  onAction,
}: {
  icon?: ReactNode;
  title: string;
  description: string;
  actionLabel?: string;
  onAction?: () => void;
}) {
  return (
    <div className="empty-state">
      <div className="empty-icon">{icon ?? <Inbox size={28} strokeWidth={1.5} />}</div>
      <h3 className="empty-title">{title}</h3>
      <p className="empty-description">{description}</p>
      {actionLabel && onAction && (
        <button type="button" className="btn btn-primary" onClick={onAction}>
          {actionLabel}
        </button>
      )}
    </div>
  );
}

export function TableSkeleton({ rows = 5 }: { rows?: number }) {
  return (
    <div className="skeleton-table-rows" aria-busy="true" aria-label="Loading data">
      {Array.from({ length: rows }).map((_, index) => (
        <div className="skeleton-row" key={index}>
          <div className="skeleton-block skeleton-line" />
          <div className="skeleton-block skeleton-line" />
          <div className="skeleton-block skeleton-line" />
          <div className="skeleton-block skeleton-line" />
          <div className="skeleton-block skeleton-line" />
        </div>
      ))}
    </div>
  );
}

export function StatusBadge({ value }: { value: string }) {
  let variant = 'badge-neutral';
  if (
    value === 'ACTIVE' ||
    value === 'SETTLED' ||
    value === 'APPROVED' ||
    value === 'CREDIT' ||
    value === 'HEALTHY'
  ) {
    variant = 'badge-success';
  } else if (value === 'PENDING_APPROVAL' || value === 'FROZEN' || value === 'MANAGER') {
    variant = 'badge-warn';
  } else if (
    value === 'REJECTED' ||
    value === 'PAST_DUE' ||
    value === 'CLOSED' ||
    value === 'DEBIT' ||
    value === 'DISCREPANCY'
  ) {
    variant = 'badge-error';
  }
  return <span className={`badge ${variant}`}>{value}</span>;
}
