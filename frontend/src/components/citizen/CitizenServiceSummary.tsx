import { AlertTriangle, CalendarClock } from 'lucide-react';
import type { PublicZone } from '../../types/network';
import type { OfficialNotice } from '../../utils/notices';
import { SkeletonBlock } from '../Loading';
import { ServiceConditionBadge } from '../StatusBadge';
import { resolveZoneCondition } from '../../utils/formatters';

interface CitizenServiceSummaryProps {
  overviewLoading: boolean;
  complaintsLoading: boolean;
  hasOverview: boolean;
  homeZone: PublicZone | null;
  zoneNotices: OfficialNotice[];
  zoneCutsCount: number;
  totalComplaints: number;
  customerNumber: string | null;
}

export function CitizenServiceSummary({
  overviewLoading,
  complaintsLoading,
  hasOverview,
  homeZone,
  zoneNotices,
  zoneCutsCount,
  totalComplaints,
  customerNumber
}: CitizenServiceSummaryProps) {
  return (
    <>
      <section className="kpi-grid" aria-label="Resumen de tu servicio">
        <article className="card">
          <span className="kpi-label">Estado de tu servicio</span>
          {overviewLoading && !hasOverview ? (
            <>
              <SkeletonBlock height={28} width="65%" />
              <SkeletonBlock height={14} width="50%" />
            </>
          ) : homeZone ? (
            <>
              <div style={{ paddingTop: 4 }}>
                <ServiceConditionBadge condition={resolveZoneCondition(homeZone)} />
              </div>
              <span className="kpi-sub">{homeZone.name}</span>
            </>
          ) : (
            <>
              <span className="kpi-value">Sin datos</span>
              <span className="kpi-sub">Consultá el estado general de red</span>
            </>
          )}
        </article>

        <article className="card">
          <span className="kpi-label">Avisos oficiales</span>
          {overviewLoading && !hasOverview ? (
            <>
              <SkeletonBlock height={28} width="35%" />
              <SkeletonBlock height={14} width="70%" />
            </>
          ) : (
            <>
              <span className="kpi-value mono">{zoneNotices.length}</span>
              <span className="kpi-sub">
                {zoneNotices.length === 0
                  ? 'Sin avisos para tu domicilio'
                  : 'Vigentes en tu sector'}
              </span>
            </>
          )}
        </article>

        <article className="card">
          <span className="kpi-label">Cortes programados</span>
          {overviewLoading && !hasOverview ? (
            <>
              <SkeletonBlock height={28} width="35%" />
              <SkeletonBlock height={14} width="65%" />
            </>
          ) : (
            <>
              <span className="kpi-value mono">{zoneCutsCount}</span>
              <span className="kpi-sub">
                {zoneCutsCount === 0
                  ? 'Sin cortes previstos'
                  : 'Revisá el botón Avisos arriba'}
              </span>
            </>
          )}
        </article>

        <article className="card">
          <span className="kpi-label">Tus reclamos</span>
          {complaintsLoading ? (
            <>
              <SkeletonBlock height={28} width="35%" />
              <SkeletonBlock height={14} width="60%" />
            </>
          ) : (
            <>
              <span className="kpi-value mono">{totalComplaints}</span>
              <span className="kpi-sub">
                {customerNumber ? `N.º de cliente ${customerNumber}` : 'Historial completo'}
              </span>
            </>
          )}
        </article>
      </section>

      {zoneNotices.length > 0 && (
        <section
          className="card notice-banner-card"
          aria-label="Comunicaciones oficiales de tu domicilio"
        >
          <div className="notice-banner-head">
            <AlertTriangle size={16} aria-hidden="true" />
            <h2>Comunicaciones oficiales para tu domicilio</h2>
          </div>
          <div className="notice-banner-list">
            {zoneNotices.map((notice) => (
              <div className="notice-banner-row" key={notice.id}>
                <span className="notice-banner-icon" aria-hidden="true">
                  {notice.kind === 'cut' ? (
                    <CalendarClock size={16} />
                  ) : (
                    <AlertTriangle size={16} />
                  )}
                </span>
                <div>
                  <strong>{notice.title}</strong>
                  <span className="muted">{notice.detail}</span>
                </div>
                {notice.meta && <span className="muted mono">{notice.meta}</span>}
              </div>
            ))}
          </div>
        </section>
      )}
    </>
  );
}
