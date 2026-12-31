import { ErrorState } from '../ErrorState';
import { InfiniteListFooter } from '../InfiniteListFooter';
import { SkeletonRows } from '../Loading';
import { messages } from '../../i18n/es-AR';
import type { AlertRule } from '../../types/alerting';
import { ruleTypeLabel, severityLabel } from './adminLabels';

interface AlertRulesTableProps {
  rules: AlertRule[];
  totalRules: number;
  pageSize: number;
  isLoading: boolean;
  isError: boolean;
  hasNextPage: boolean;
  isFetchingNextPage: boolean;
  onRetry: () => void;
  onLoadMore: () => void;
}

export function AlertRulesTable({
  rules,
  totalRules,
  pageSize,
  isLoading,
  isError,
  hasNextPage,
  isFetchingNextPage,
  onRetry,
  onLoadMore
}: AlertRulesTableProps) {
  return (
    <article className="card">
      <div className="complaints-card-head">
        <h2>{messages.admin.rulesTitle}</h2>
        {!isLoading && totalRules > 0 && (
          <span className="muted mono">
            Mostrando {rules.length} de {totalRules}
          </span>
        )}
      </div>
      {isLoading ? (
        <SkeletonRows count={5} />
      ) : isError ? (
        <ErrorState
          kind="error"
          compact
          title="No pudimos cargar las reglas"
          description="Revisá tu conexión e intentá nuevamente."
          onRetry={onRetry}
        />
      ) : (
        <>
          <div className="stack-list">
            {rules.map((r) => (
              <div className="item-row" key={r.id}>
                <div>
                  <strong>{ruleTypeLabel(r.ruleType)}</strong>
                  <span className="muted mono">
                    Umbral: {r.thresholdValue} · Confirmación: {r.confirmationReadings}
                  </span>
                </div>
                <span className="status-indicator">
                  <span
                    className={`status-dot ${r.severity === 'CRITICAL' ? 'status-out' : 'status-at-risk'}`}
                    aria-hidden="true"
                  />
                  <span>{severityLabel(r.severity)}</span>
                </span>
              </div>
            ))}
          </div>
          {totalRules > pageSize && (
            <InfiniteListFooter
              hasNextPage={hasNextPage}
              isFetchingNextPage={isFetchingNextPage}
              onLoadMore={onLoadMore}
              loadingLabel="Cargando más reglas..."
              loadMoreLabel="Cargar más reglas"
              endLabel="No hay más reglas para mostrar."
            />
          )}
        </>
      )}
    </article>
  );
}
