import { messages } from '../../i18n/es-AR';
import type { OperatorAlert } from '../../types/alerting';
import { EmptyStateVector } from '../CivicVector';
import { SkeletonRows, Spinner } from '../Loading';

interface OperatorAlertsCardProps {
  alerts: OperatorAlert[];
  isLoading: boolean;
  isAcknowledging: boolean;
  isResolving: boolean;
  onAcknowledge: (id: string) => void;
  onResolve: (id: string) => void;
}

export function OperatorAlertsCard({
  alerts,
  isLoading,
  isAcknowledging,
  isResolving,
  onAcknowledge,
  onResolve
}: OperatorAlertsCardProps) {
  return (
    <article className="card">
      <h2>{messages.operator.alertsTitle}</h2>
      {isLoading ? (
        <SkeletonRows count={2} />
      ) : alerts.length > 0 ? (
        <div className="stack-list">
          {alerts.map((a) => (
            <div className="item-row" key={a.id}>
              <div>
                <strong>
                  {a.tankCode ?? a.zoneCode} ·{' '}
                  {messages.admin.ruleTypes[
                    a.ruleType as keyof typeof messages.admin.ruleTypes
                  ] ?? a.ruleType}
                </strong>
                <span className="muted">{a.message}</span>
              </div>
              <div className="row-actions">
                {a.status === 'OPEN' && (
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    disabled={isAcknowledging}
                    onClick={() => onAcknowledge(a.id)}
                  >
                    {isAcknowledging && <Spinner />}
                    <span>{messages.operator.acknowledge}</span>
                  </button>
                )}
                {a.status !== 'RESOLVED' && (
                  <button
                    type="button"
                    className="btn btn-primary btn-sm"
                    disabled={isResolving}
                    onClick={() => onResolve(a.id)}
                  >
                    {isResolving && <Spinner />}
                    <span>{messages.operator.resolve}</span>
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>
      ) : (
        <div className="empty-state">
          <EmptyStateVector kind="alerts" />
          <span>{messages.portal.alertsEmpty}</span>
        </div>
      )}
    </article>
  );
}
