import { ArrowLeft, CalendarClock, CheckCircle2 } from 'lucide-react';
import { Link } from 'react-router-dom';
import { EmptyStateVector } from '../components/CivicVector';
import { ServiceUnavailableState } from '../components/ErrorState';
import { SkeletonRows } from '../components/Loading';
import { ServiceConditionBadge } from '../components/StatusBadge';
import { usePublicCuts, usePublicOverviewLive } from '../hooks/usePublicData';
import { messages } from '../i18n/es-AR';
import { formatDateTime } from '../utils/formatters';

export function CutsAndAlertsPage() {
  const { overview, overviewQuery, retryAll } = usePublicOverviewLive();
  const cutsQuery = usePublicCuts();

  const zoneNameById = new Map<string, string>();
  const tankByZoneId = new Map<string, { name: string }>();
  if (overview) {
    const tankMap = new Map((overview.tanks ?? []).map((tank) => [tank.id, tank]));
    for (const zone of overview.zones) {
      zoneNameById.set(zone.id, zone.name);
      const tank = zone.tankId ? tankMap.get(zone.tankId) : undefined;
      if (tank) {
        tankByZoneId.set(zone.id, { name: tank.name });
      }
    }
  }

  const allCuts = cutsQuery.data?.items ?? [];
  const upcomingCuts = allCuts.filter(
    (cut) => cut.status === 'ACTIVE' || cut.status === 'SCHEDULED'
  );
  const completedCuts = allCuts.filter((cut) => cut.status === 'COMPLETED');

  if (overviewQuery.isError && !overview) {
    return (
      <ServiceUnavailableState
        error={overviewQuery.error}
        onRetry={retryAll}
        isRetrying={overviewQuery.isFetching}
      />
    );
  }

  return (
    <main id="main-content" tabIndex={-1} className="page-shell">
      <section className="status-strip" aria-label={messages.nav.cuts}>
        <div className="status-strip-title">
          <h1>{messages.nav.cuts}</h1>
        </div>
        <div className="row-actions">
          <Link to="/" className="btn btn-secondary">
            <ArrowLeft size={16} aria-hidden="true" />
            <span>{messages.nav.publicPortal}</span>
          </Link>
        </div>
      </section>

      <section className="two-col-grid">
        <article id="alertas" className="card">
          <h2>{messages.portal.alertsTitle}</h2>
          {overviewQuery.isLoading && !overview ? (
            <SkeletonRows count={3} />
          ) : overview && overview.activeAlerts.length > 0 ? (
            <div className="stack-list">
              {overview.activeAlerts.map((alert) => {
                const resolvedZoneName =
                  (alert.zoneId ? zoneNameById.get(alert.zoneId) : undefined) ??
                  alert.zoneName ??
                  'Sector';
                return (
                  <div className="item-row" key={alert.id}>
                    <div>
                      <strong>{resolvedZoneName}</strong>
                      <span className="muted">{alert.publicMessage}</span>
                    </div>
                    {alert.serviceCondition ? (
                      <ServiceConditionBadge condition={alert.serviceCondition} />
                    ) : (
                      <span
                        className={`status-badge ${alert.severity === 'CRITICAL' ? 'status-out' : 'status-at-risk'}`}
                      >
                        {messages.severity[alert.severity]}
                      </span>
                    )}
                  </div>
                );
              })}
            </div>
          ) : (
            <div className="empty-state">
              <EmptyStateVector kind="alerts" />
              <span>{messages.portal.alertsEmpty}</span>
            </div>
          )}
        </article>

        <article id="cortes" className="card">
          <h2>{messages.portal.cutsTitle}</h2>
          {cutsQuery.isLoading ? (
            <SkeletonRows count={3} />
          ) : upcomingCuts.length > 0 ? (
            <div className="stack-list">
              {upcomingCuts.map((cut) => {
                const tank = tankByZoneId.get(cut.zoneId);
                const resolvedZoneName = zoneNameById.get(cut.zoneId) ?? cut.zoneName;
                return (
                  <Link
                    to={`/?zone=${encodeURIComponent(cut.zoneId)}`}
                    className="item-row item-row-btn"
                    key={cut.id}
                  >
                    <div>
                      <strong>{resolvedZoneName}</strong>
                      {tank && <span className="muted">Tanque: {tank.name}</span>}
                      <span className="muted">{cut.reason}</span>
                      <span className="muted">
                        Inicio: {formatDateTime(cut.startsAt)} · Posible vuelta: {formatDateTime(cut.endsAt)}
                      </span>
                    </div>
                    <span className="status-badge status-cut">
                      <CalendarClock size={14} aria-hidden="true" />
                      <span>{cut.status === 'ACTIVE' ? 'En curso' : messages.status.SCHEDULED_CUT}</span>
                    </span>
                  </Link>
                );
              })}
            </div>
          ) : (
            <div className="empty-state">
              <EmptyStateVector kind="cuts" />
              <span>{messages.portal.cutsEmpty}</span>
            </div>
          )}
        </article>
      </section>

      {completedCuts.length > 0 && (
        <section className="card">
          <details className="history-details">
            <summary className="history-summary">
              <span>{messages.portal.cutsHistoryTitle}</span>
              <span className="muted">{completedCuts.length}</span>
            </summary>
            <div className="stack-list history-list">
              {completedCuts.map((cut) => {
                const resolvedZoneName = zoneNameById.get(cut.zoneId) ?? cut.zoneName;
                return (
                  <div className="item-row" key={cut.id}>
                    <div>
                      <strong>{resolvedZoneName}</strong>
                      <span className="muted">{cut.reason}</span>
                      <span className="muted">
                        Realizado: {formatDateTime(cut.startsAt)} a {formatDateTime(cut.endsAt)}
                      </span>
                    </div>
                    <span className="status-indicator">
                      <CheckCircle2 size={15} aria-hidden="true" />
                      <span>Finalizado</span>
                    </span>
                  </div>
                );
              })}
            </div>
          </details>
        </section>
      )}
    </main>
  );
}
