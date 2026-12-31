import { render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, mock } from 'bun:test';
import { App } from '../src/App';
import { stubFetch } from './utils';

globalThis.EventSource = class {
  addEventListener() {}
  close() {}
} as unknown as typeof EventSource;

afterEach(() => {
  mock.restore();
});

describe('App', () => {
  it('renders map-first public portal without live badge', async () => {
    stubFetch(async (url: string) => {
      if (url.includes('/api/v1/public/overview')) {
        return new Response(
          JSON.stringify({
            updatedAt: '2026-12-25T19:00:00Z',
            overallCondition: 'NORMAL_PRESSURE',
            totalZones: 1,
            normalZones: 1,
            atRiskZones: 0,
            outOfServiceZones: 0,
            scheduledCutZones: 0,
            activeAlertsCount: 0,
            zones: [],
            activeAlerts: [],
            activeCuts: []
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
    });

    render(<App />);
    expect(screen.getByRole('heading', { name: 'Estado del servicio' })).toBeInTheDocument();
    expect(screen.getAllByRole('link', { name: /Hacer un reclamo/i }).length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText(/Entorno de demostración independiente/i)).toBeInTheDocument();
    expect(screen.queryByText(/En vivo/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/Municipalidad de Santo Tomé/i)).not.toBeInTheDocument();
  });
});
