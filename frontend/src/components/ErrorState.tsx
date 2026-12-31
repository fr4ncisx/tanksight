import { CloudOff, MapPinOff, RefreshCw, ShieldAlert } from 'lucide-react';
import { Link } from 'react-router-dom';
import { ApiError } from '../api/client';
import { messages } from '../i18n/es-AR';
import { Spinner } from './Loading';

export type ErrorStateKind = 'not-found' | 'restricted' | 'error';

interface ErrorStateProps {
  kind: ErrorStateKind;
  title: string;
  description: string;
  code?: string;
  actionLabel?: string;
  actionTo?: string;
  onRetry?: () => void;
  retryLabel?: string;
  isRetrying?: boolean;
  secondaryLabel?: string;
  secondaryTo?: string;
  compact?: boolean;
}

const ICON_BY_KIND = {
  'not-found': MapPinOff,
  restricted: ShieldAlert,
  error: CloudOff
} as const;

export function ErrorState({
  kind,
  title,
  description,
  code,
  actionLabel,
  actionTo,
  onRetry,
  retryLabel = 'Reintentar',
  isRetrying = false,
  secondaryLabel,
  secondaryTo,
  compact = false
}: ErrorStateProps) {
  const Icon = ICON_BY_KIND[kind];
  const iconSize = compact ? 28 : 40;

  const content = (
    <section
      className={`card error-state-card${compact ? ' is-compact' : ''}`}
      role={kind === 'error' ? 'alert' : undefined}
    >
      <div className={`error-state-emblem is-${kind}`} aria-hidden="true">
        <Icon size={iconSize} strokeWidth={1.75} />
      </div>
      {code && <span className="error-state-code mono">{code}</span>}
      <div className="error-state-copy">
        {compact ? <h3>{title}</h3> : <h1>{title}</h1>}
        <p className="muted">{description}</p>
      </div>
      {(actionTo || onRetry || secondaryTo) && (
        <div className="error-state-actions">
          {onRetry && (
            <button type="button" className="btn btn-primary" onClick={onRetry} disabled={isRetrying}>
              {isRetrying ? <Spinner /> : <RefreshCw size={16} aria-hidden="true" />}
              <span>{retryLabel}</span>
            </button>
          )}
          {actionTo && actionLabel && (
            <Link to={actionTo} className="btn btn-primary">
              {actionLabel}
            </Link>
          )}
          {secondaryTo && secondaryLabel && (
            <Link to={secondaryTo} className="btn btn-secondary">
              {secondaryLabel}
            </Link>
          )}
        </div>
      )}
    </section>
  );

  if (compact) {
    return content;
  }

  return <main id="main-content" tabIndex={-1} className="page-shell error-state-shell">{content}</main>;
}

export function ServiceUnavailableState({
  error,
  onRetry,
  isRetrying = false
}: {
  error: unknown;
  onRetry: () => void;
  isRetrying?: boolean;
}) {
  const isTimeout = error instanceof ApiError && error.code === 'REQUEST_TIMEOUT';
  const code =
    error instanceof ApiError && error.status >= 500 ? String(error.status) : undefined;
  return (
    <ErrorState
      kind="error"
      code={code}
      title={isTimeout ? messages.portal.timeoutTitle : messages.portal.unavailableTitle}
      description={
        isTimeout ? messages.portal.timeoutDescription : messages.portal.unavailableDescription
      }
      onRetry={onRetry}
      retryLabel={messages.portal.retry}
      isRetrying={isRetrying}
    />
  );
}
