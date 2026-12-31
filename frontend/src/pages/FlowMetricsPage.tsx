import { useState } from 'react';
import { ArrowLeft } from 'lucide-react';
import { Link } from 'react-router-dom';
import {
  Area,
  AreaChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis
} from 'recharts';
import { ServiceUnavailableState } from '../components/ErrorState';
import { SkeletonBlock, SkeletonRows } from '../components/Loading';
import { usePublicFlow, usePublicOverviewLive } from '../hooks/usePublicData';
import { messages } from '../i18n/es-AR';
import { supportsHover } from '../utils/dom';
import { formatBucketLabel, formatNumberAr } from '../utils/formatters';

const RANGE_OPTIONS: ReadonlyArray<{ value: '24h' | '7d' | '30d'; label: string }> = [
  { value: '24h', label: '24 horas' },
  { value: '7d', label: '7 días' },
  { value: '30d', label: '30 días' }
];

function parseChartIndex(state: unknown, maxLength: number): number | null {
  if (!state || typeof state !== 'object' || !('activeTooltipIndex' in state)) {
    return null;
  }
  const raw = (state as { activeTooltipIndex?: unknown }).activeTooltipIndex;
  const parsed = typeof raw === 'number' ? raw : Number(raw);
  if (!Number.isInteger(parsed) || parsed < 0 || parsed >= maxLength) {
    return null;
  }
  return parsed;
}

function EmptyChartTooltip() {
  return null;
}

export function FlowMetricsPage() {
  const [range, setRange] = useState<'24h' | '7d' | '30d'>('24h');
  const [selectedIndex, setSelectedIndex] = useState<number | null>(null);
  const [hoverIndex, setHoverIndex] = useState<number | null>(null);
  const { overview, overviewQuery, retryAll } = usePublicOverviewLive();
  const flowQuery = usePublicFlow(range);

  const chartData = (flowQuery.data?.buckets ?? []).map((b) => ({
    label: formatBucketLabel(b.bucketStart, range),
    inflow: b.totalInflowM3h,
    outflow: b.totalOutflowM3h
  }));

  const canHover = supportsHover();
  const safeSelected =
    !canHover && selectedIndex !== null && selectedIndex < chartData.length ? selectedIndex : null;
  const safeHover = hoverIndex !== null && hoverIndex < chartData.length ? hoverIndex : null;
  const activeIndex = safeHover ?? safeSelected ?? (chartData.length > 0 ? chartData.length - 1 : -1);
  const activePoint = activeIndex >= 0 ? chartData[activeIndex] : null;
  const isHistorical =
    activePoint !== null && activeIndex < chartData.length - 1;

  const handleRangeChange = (next: '24h' | '7d' | '30d') => {
    setRange(next);
    setSelectedIndex(null);
    setHoverIndex(null);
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
      <section className="status-strip" aria-label={messages.nav.flow}>
        <div className="status-strip-title">
          <h1>{messages.nav.flow}</h1>
          <p className="portal-summary-line">{messages.portal.flowChartHint}</p>
        </div>
        <div className="row-actions">
          <Link to="/" className="btn btn-secondary">
            <ArrowLeft size={16} aria-hidden="true" />
            <span>{messages.nav.publicPortal}</span>
          </Link>
        </div>
      </section>

      <section id="caudal" className="card">
        <div className="map-header" style={{ padding: 0, borderBottom: 'none' }}>
          <h2>{messages.portal.flowChartTitle}</h2>
          <div className="range-tabs" role="tablist" aria-label="Rango histórico">
            {RANGE_OPTIONS.map((item) => (
              <button
                key={item.value}
                type="button"
                role="tab"
                aria-selected={range === item.value}
                className={`range-tab${range === item.value ? ' active' : ''}`}
                onClick={() => handleRangeChange(item.value)}
              >
                {item.label}
              </button>
            ))}
          </div>
        </div>
        {flowQuery.isLoading ? (
          <SkeletonBlock height={280} />
        ) : chartData.length > 0 && activePoint ? (
          <>
            <div className="flow-chips-row" role="status" aria-live="polite">
              <span className="flow-chip">
                <span className="flow-chip-dot is-inflow" aria-hidden="true" />
                <span className="flow-chip-label">{messages.portal.inflowSeries}</span>
                <strong className="mono">{formatNumberAr(activePoint.inflow, 1)} m³/h</strong>
              </span>
              <span className="flow-chip">
                <span className="flow-chip-dot is-outflow" aria-hidden="true" />
                <span className="flow-chip-label">{messages.portal.outflowSeries}</span>
                <strong className="mono">{formatNumberAr(activePoint.outflow, 1)} m³/h</strong>
              </span>
              <span className="flow-chip flow-chip-time">
                <span className="mono">
                  {isHistorical ? activePoint.label : `Actual · ${activePoint.label}`}
                </span>
              </span>
              {safeSelected !== null && (
                <button
                  type="button"
                  className="flow-chip-reset"
                  onClick={() => {
                    setSelectedIndex(null);
                    setHoverIndex(null);
                  }}
                >
                  Volver al actual
                </button>
              )}
            </div>
            <div className="chart-wrap">
              <ResponsiveContainer width="100%" height="100%">
                <AreaChart
                  data={chartData}
                  onMouseMove={(state) => {
                    const idx = parseChartIndex(state, chartData.length);
                    if (idx !== null) {
                      setHoverIndex(idx);
                    }
                  }}
                  onMouseLeave={() => setHoverIndex(null)}
                  onClick={(state) => {
                    if (supportsHover()) {
                      return;
                    }
                    const idx = parseChartIndex(state, chartData.length);
                    if (idx !== null) {
                      setSelectedIndex(idx === chartData.length - 1 ? null : idx);
                    }
                  }}
                >
                  <CartesianGrid strokeDasharray="3 3" stroke="var(--border-subtle)" />
                  <XAxis
                    dataKey="label"
                    stroke="var(--ink-muted)"
                    tick={{ fill: 'var(--ink-secondary)', fontSize: 12 }}
                    minTickGap={28}
                  />
                  <YAxis
                    stroke="var(--ink-muted)"
                    tick={{ fill: 'var(--ink-secondary)', fontSize: 12 }}
                    width={52}
                  />
                  <Tooltip
                    content={<EmptyChartTooltip />}
                    cursor={{ stroke: 'var(--ink-secondary)', strokeWidth: 1.5, strokeDasharray: '4 4' }}
                  />
                  <Area
                    type="monotone"
                    dataKey="inflow"
                    name={messages.portal.inflowSeries}
                    stroke="var(--brand-primary)"
                    strokeWidth={2}
                    fill="var(--brand-primary)"
                    fillOpacity={0.14}
                    isAnimationActive={false}
                    activeDot={{ r: 5, fill: 'var(--brand-primary)', stroke: 'var(--surface-card)', strokeWidth: 2 }}
                  />
                  <Area
                    type="monotone"
                    dataKey="outflow"
                    name={messages.portal.outflowSeries}
                    stroke="var(--status-normal)"
                    strokeWidth={2}
                    fill="var(--status-normal)"
                    fillOpacity={0.14}
                    isAnimationActive={false}
                    activeDot={{ r: 5, fill: 'var(--status-normal)', stroke: 'var(--surface-card)', strokeWidth: 2 }}
                  />
                </AreaChart>
              </ResponsiveContainer>
            </div>
          </>
        ) : (
          <div className="empty-state">{messages.portal.flowChartEmpty}</div>
        )}
      </section>

      <section className="card">
        <div className="complaints-card-head">
          <h2>Caudal por tanque y cisterna</h2>
          <span className="muted table-unit-note">Valores en m³/h</span>
        </div>
        {overviewQuery.isLoading && !overview ? (
          <SkeletonRows count={5} />
        ) : overview && (overview.tanks?.length ?? 0) > 0 ? (
          <div className="table-scroll">
            <table className="responsive-table flow-table">
              <thead>
                <tr>
                  <th>Código</th>
                  <th>Tanque / cisterna</th>
                  <th>Ingreso</th>
                  <th>Salida</th>
                  <th>Diferencia</th>
                </tr>
              </thead>
              <tbody>
                {(overview.tanks ?? []).map((tank) => {
                  const inflow = tank.inflowM3h ?? 0;
                  const outflow = tank.outflowM3h ?? 0;
                  const balance = inflow - outflow;
                  return (
                    <tr key={tank.id}>
                      <td className="mono" data-label="Código" data-role="code">
                        {tank.code}
                      </td>
                      <td data-label="Tanque / cisterna" data-role="title">
                        {tank.name}
                      </td>
                      <td className="mono" data-label="Ingreso" data-role="metric">
                        {formatNumberAr(inflow, 1)}
                      </td>
                      <td className="mono" data-label="Salida" data-role="metric">
                        {formatNumberAr(outflow, 1)}
                      </td>
                      <td
                        className={`mono ${balance >= 0 ? 'flow-diff-pos' : 'flow-diff-neg'}`}
                        data-label="Diferencia"
                        data-role="metric"
                      >
                        {balance >= 0
                          ? `+${formatNumberAr(balance, 1)}`
                          : formatNumberAr(balance, 1)}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        ) : (
          <div className="empty-state">Sin lecturas por tanque.</div>
        )}
      </section>
    </main>
  );
}
