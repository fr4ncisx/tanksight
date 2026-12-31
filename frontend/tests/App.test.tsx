import { render, screen } from '@testing-library/react';
import { describe, expect, it, mock } from 'bun:test';
import { App } from '../src/App';

globalThis.EventSource = class {
  addEventListener() {}
  close() {}
} as unknown as typeof EventSource;

globalThis.fetch = mock(async (url: string) => {
  if (url.includes('/api/v1/public/overview')) {
    return new Response(
      JSON.stringify({
        updatedAt: '2026-12-25T19:00:00Z',
        totalZones: 1,
        normalZones: 1,
        atRiskZones: 0,
        outOfServiceZones: 0,
        scheduledCutZones: 0,
        activeAlertsCount: 0,
        totalInflowM3h: 500,
        totalOutflowM3h: 480,
        totalInflowLs: 138.89,
        totalOutflowLs: 133.33,
        zones: [],
        activeAlerts: [],
        activeCuts: []
      }),
      { status: 200, headers: { 'Content-Type': 'application/json' } }
    );
  }
  if (url.includes('/api/v1/public/metrics/flow')) {
    return new Response(
      JSON.stringify({
        range: '24h',
        latestTotalInflowM3h: 500,
        latestTotalOutflowM3h: 480,
        latestTotalInflowLs: 138.89,
        latestTotalOutflowLs: 133.33,
        buckets: []
      }),
      { status: 200, headers: { 'Content-Type': 'application/json' } }
    );
  }
  if (url.includes('/api/v1/public/scheduled-cuts')) {
    return new Response(
      JSON.stringify({ items: [], page: 0, size: 20, totalElements: 0 }),
      { status: 200, headers: { 'Content-Type': 'application/json' } }
    );
  }
  return new Response('{}', { status: 401 });
}) as unknown as typeof fetch;

describe('App', () => {
  it('renders map-first public portal without live badge', async () => {
    render(<App />);
    expect(screen.getByRole('heading', { name: 'Estado del servicio' })).toBeInTheDocument();
    expect(screen.getAllByRole('link', { name: /Hacer un reclamo/i }).length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText(/Entorno de demostración independiente/i)).toBeInTheDocument();
    expect(screen.queryByText(/En vivo/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/Municipalidad de Santo Tomé/i)).not.toBeInTheDocument();
  });
});
