import { useEffect, useState } from 'react';
import { Droplets } from 'lucide-react';
import { Link, useSearchParams } from 'react-router-dom';
import { CisternLegendIcon, WaterTowerLegendIcon } from '../components/CivicVector';
import { ServiceUnavailableState } from '../components/ErrorState';
import { SkeletonBlock, SkeletonRows } from '../components/Loading';
import { StatusBadge } from '../components/StatusBadge';
import { ZoneMap } from '../components/ZoneMap';
import { usePublicCuts, usePublicFlow, usePublicOverviewLive } from '../hooks/usePublicData';
import { messages } from '../i18n/es-AR';
import { aqueductInflowStatus, formatNumberAr } from '../utils/formatters';

export function PublicPortalPage() {
  const [searchParams] = useSearchParams();
  const initialZone = searchParams.get('zone');
  const [focusedZoneId, setFocusedZoneId] = useState<string | null>(initialZone);
  const [selectedTankId, setSelectedTankId] = useState<string | null>(null);

  useEffect(() => {
    if (initialZone) {
      setFocusedZoneId(initialZone);
      setSelectedTankId(null);
    }
  }, [initialZone]);

  const { overview, overviewQuery, retryAll } = usePublicOverviewLive();
  const flowQuery = usePublicFlow('24h');
  const cutsQuery = usePublicCuts();

  const activeCuts = (cutsQuery.data?.items ?? overview?.activeCuts ?? []).filter(
    (cut) => cut.status === 'ACTIVE' || cut.status === 'SCHEDULED'
  );
  const buckets = flowQuery.data?.buckets ?? [];
  const averageInflowM3h =
    buckets.length > 0
      ? buckets.reduce((sum, item) => sum + item.totalInflowM3h, 0) / buckets.length
      : null;
  const aqueductStatus = overview ? aqueductInflowStatus(overview, averageInflowM3h) : null;
  const issueZones = overview
    ? overview.zones.filter((zone) => zone.status !== 'NORMAL')
    : [];
  const summaryLine = overview
    ? issueZones.length === 0
      ? `Los ${overview.totalZones} barrios funcionan con servicio normal.`
      : `${overview.normalZones} de ${overview.totalZones} barrios funcionan con normalidad. Requieren atención: ${issueZones.map((zone) => zone.name).join(', ')}.`
    : null;

  const focusZoneOnMap = (zoneId: string) => {
    setSelectedTankId(null);
    setFocusedZoneId((prev) => (prev === zoneId ? null : zoneId));
  };

  const handleSelectTank = (tankId: string | null) => {
    setFocusedZoneId(null);
    setSelectedTankId(tankId);
  };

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
      <section className="status-strip" aria-label={messages.portal.heading}>
        <div className="status-strip-title">
          <h1>{messages.portal.heading}</h1>
          {summaryLine && <p className="portal-summary-line">{summaryLine}</p>}
        </div>
        <div className="row-actions">
          <Link to="/citizen" className="btn btn-primary">
            <span>{messages.portal.ctaComplaint}</span>
          </Link>
        </div>
      </section>

      <section className="kpi-grid" aria-label="Indicadores principales">
        <article className="card kpi-card kpi-aqueduct">
          <div className="kpi-head-row">
            <span className="kpi-label">Acueducto Desvío Arijón</span>
            {aqueductStatus && (
              <span className="status-indicator">
                <span className={`status-dot ${aqueductStatus.toneClass}`} aria-hidden="true" />
                <span>{aqueductStatus.label}</span>
              </span>
            )}
          </div>
          {overview ? (
            <>
              <span className="kpi-value mono">{formatNumberAr(overview.totalInflowM3h, 0)} m³/h</span>
              <span className="kpi-sub">
                {formatNumberAr(overview.totalInflowM3h / 3.6, 0)} litros por segundo · {messages.portal.kpiInflow}
              </span>
            </>
          ) : (
            <>
              <SkeletonBlock height={30} width="65%" />
              <SkeletonBlock height={14} width="45%" />
            </>
          )}
        </article>
        <article className="card kpi-card">
          <span className="kpi-label">{messages.portal.kpiOutflow}</span>
          {overview ? (
            <>
              <span className="kpi-value mono">{formatNumberAr(overview.totalOutflowM3h, 0)} m³/h</span>
              <span className="kpi-sub">{formatNumberAr(overview.totalOutflowM3h / 3.6, 0)} litros por segundo</span>
            </>
          ) : (
            <>
              <SkeletonBlock height={30} width="65%" />
              <SkeletonBlock height={14} width="45%" />
            </>
          )}
        </article>
        <article className="card kpi-card">
          <span className="kpi-label">{messages.portal.kpiZones}</span>
          {overview ? (
            <>
              <span className="kpi-value mono">
                {overview.normalZones} / {overview.totalZones}
              </span>
              <span className="kpi-sub">
                {overview.atRiskZones} en riesgo · {overview.outOfServiceZones} sin servicio
              </span>
            </>
          ) : (
            <>
              <SkeletonBlock height={30} width="50%" />
              <SkeletonBlock height={14} width="70%" />
            </>
          )}
        </article>
        <article className="card kpi-card">
          <span className="kpi-label">{messages.portal.kpiAlerts}</span>
          {overview ? (
            <>
              <span className="kpi-value mono">{overview.activeAlertsCount}</span>
              <span className="kpi-sub">
                {`${activeCuts.length} ${activeCuts.length === 1 ? 'zona con corte programado' : 'zonas con corte programado'}`}
              </span>
            </>
          ) : (
            <>
              <SkeletonBlock height={30} width="35%" />
              <SkeletonBlock height={14} width="75%" />
            </>
          )}
        </article>
      </section>

      <section id="mapa" className="portal-main-grid">
        <article className="card map-card">
          <div className="map-header">
            <div className="map-header-copy">
              <h2>{messages.portal.mapTitle}</h2>
              <span className="map-hint muted map-hint-desktop">{messages.portal.mapHintDesktop}</span>
              <span className="map-hint muted map-hint-mobile">{messages.portal.mapHintMobile}</span>
            </div>
            <Droplets size={18} aria-hidden="true" />
          </div>
          <ZoneMap
            zones={overview?.zones ?? []}
            tanks={overview?.tanks ?? []}
            cuts={activeCuts}
            selectedTankId={selectedTankId}
            focusedZoneId={focusedZoneId}
            onSelectTank={handleSelectTank}
          />
          <div className="legend-row">
            <span className="legend-line-item">
              <WaterTowerLegendIcon />
              <span>{messages.portal.legendTank}</span>
            </span>
            <span className="legend-line-item">
              <CisternLegendIcon />
              <span>{messages.portal.legendCistern}</span>
            </span>
            <span className="legend-line-item">
              <span className="legend-line-swatch" aria-hidden="true" />
              <span>{messages.portal.legendSector}</span>
            </span>
            {(['NORMAL', 'AT_RISK', 'OUT_OF_SERVICE', 'SCHEDULED_CUT'] as const).map((status) => (
              <StatusBadge key={status} status={status} />
            ))}
          </div>
        </article>

        <article className="card">
          <h2>{messages.portal.zonesTitle}</h2>
          {overviewQuery.isLoading && !overview ? (
            <SkeletonRows count={5} />
          ) : overview && overview.zones.length > 0 ? (
            <div className="stack-list">
              {overview.zones.map((zone) => (
                <button
                  type="button"
                  className={`item-row item-row-btn${focusedZoneId === zone.id ? ' selected' : ''}`}
                  key={zone.id}
                  aria-pressed={focusedZoneId === zone.id}
                  onClick={() => focusZoneOnMap(zone.id)}
                >
                  <div>
                    <strong>{zone.name}</strong>
                    {zone.activeAlertsCount > 0 && (
                      <span className="muted">
                        {`${zone.activeAlertsCount} ${zone.activeAlertsCount === 1 ? 'alerta activa' : 'alertas activas'}`}
                      </span>
                    )}
                  </div>
                  <StatusBadge status={zone.status} />
                </button>
              ))}
            </div>
          ) : (
            <div className="empty-state">{messages.portal.zonesEmpty}</div>
          )}
        </article>
      </section>
    </main>
  );
}
