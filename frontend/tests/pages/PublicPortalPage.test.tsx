import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, describe, expect, it, mock, spyOn } from 'bun:test';
import { CutsAndAlertsPage } from '../../src/pages/CutsAndAlertsPage';
import { FlowMetricsPage } from '../../src/pages/FlowMetricsPage';
import { PublicPortalPage } from '../../src/pages/PublicPortalPage';
import { stubFetch } from '../utils';

mock.module('../../src/components/ZoneMap', () => ({
  ZoneMap: ({ zones, tanks }: { zones: unknown[]; tanks?: unknown[] }) => (
    <div role="region" aria-label="Mapa de cisternas y sectores">
      Zonas:{zones.length} Tanques:{tanks?.length ?? 0}
    </div>
  )
}));

type Listener = (ev: MessageEvent<string>) => void;
const listeners = new Map<string, Listener[]>();
let onErrorHandler: (() => void) | null = null;
let wasClosed = false;

class MockEventSource {
  set onerror(fn: (() => void) | null) {
    onErrorHandler = fn;
  }

  addEventListener(type: string, fn: Listener) {
    const list = listeners.get(type) ?? [];
    list.push(fn);
    listeners.set(type, list);
  }

  close() {
    wasClosed = true;
  }
}

function emitSse(type: string, data: string) {
  for (const fn of listeners.get(type) ?? []) {
    fn({ data } as MessageEvent<string>);
  }
}

globalThis.EventSource = MockEventSource as unknown as typeof EventSource;

afterEach(() => {
  mock.restore();
  mock.clearAllMocks();
  listeners.clear();
  onErrorHandler = null;
  wasClosed = false;
});

function mockPublicEndpoints() {
  return stubFetch(async (url) => {
    const target = String(url);
    if (target.includes('/api/v1/public/overview')) {
      return new Response(
        JSON.stringify({
          updatedAt: '2026-12-25T15:00:00Z',
          totalZones: 1,
          normalZones: 0,
          atRiskZones: 0,
          outOfServiceZones: 1,
          scheduledCutZones: 0,
          activeAlertsCount: 1,
          totalInflowM3h: 400,
          totalOutflowM3h: 450,
          totalInflowLs: 111.1,
          totalOutflowLs: 125.0,
          zones: [
            {
              id: 'z1',
              code: 'ZONE-CENTRO',
              name: 'Centro',
              tankId: 't1',
              polygonGeoJson: '{}',
              status: 'OUT_OF_SERVICE',
              activeAlertsCount: 1,
              updatedAt: '2026-12-25T15:00:00Z'
            }
          ],
          tanks: [
            {
              id: 't1',
              code: 'ST-T01',
              name: 'Tanque Central',
              latitude: -31.66605,
              longitude: -60.77345,
              dataConfidence: 'VERIFIED'
            }
          ],
          activeAlerts: [
            {
              id: 'a1',
              zoneId: 'z1',
              zoneCode: 'ZONE-CENTRO',
              zoneName: 'Centro',
              severity: 'CRITICAL',
              status: 'OPEN',
              derivedZoneStatus: 'OUT_OF_SERVICE',
              publicMessage: 'Sin suministro en sector centro',
              openedAt: '2026-12-25T14:55:00Z',
              resolvedAt: null
            }
          ],
          activeCuts: []
        }),
        { status: 200 }
      );
    }
    if (target.includes('/api/v1/public/metrics/flow')) {
      return new Response(
        JSON.stringify({
          range: '24h',
          latestTotalInflowM3h: 400,
          latestTotalOutflowM3h: 450,
          latestTotalInflowLs: 111.1,
          latestTotalOutflowLs: 125.0,
          buckets: [
            {
              bucketStart: '2026-12-25T14:55:00Z',
              totalInflowM3h: 400,
              totalOutflowM3h: 450,
              totalInflowLs: 111.1,
              totalOutflowLs: 125.0,
              sampleCount: 1
            }
          ]
        }),
        { status: 200 }
      );
    }
    return new Response(
      JSON.stringify({
        items: [
          {
            id: 'c1',
            zoneId: 'z1',
            zoneCode: 'ZONE-CENTRO',
            zoneName: 'Centro',
            startsAt: '2026-12-25T16:00:00Z',
            endsAt: '2026-12-25T18:00:00Z',
            reason: 'Reparación cañería',
            status: 'SCHEDULED'
          }
        ],
        page: 0,
        size: 20,
        totalElements: 1
      }),
      { status: 200 }
    );
  });
}

function renderRoutes(initialEntry: string) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[initialEntry]}>
        <Routes>
          <Route path="/" element={<PublicPortalPage />} />
          <Route path="/cuts" element={<CutsAndAlertsPage />} />
          <Route path="/flow" element={<FlowMetricsPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Decoupled public views', () => {
  it('renders compact overview portal and handles live updates', async () => {
    mockPublicEndpoints();
    const { unmount } = renderRoutes('/');
    await waitFor(() => expect(screen.getByText('400 m³/h')).toBeInTheDocument());
    expect(screen.getByText('Zonas:1 Tanques:1')).toBeInTheDocument();

    act(() => {
      onErrorHandler?.();
    });
    expect(screen.queryByRole('status')).not.toBeInTheDocument();
    expect(screen.queryByText(/Reconectando/i)).not.toBeInTheDocument();

    act(() => {
      emitSse('heartbeat', '{}');
      emitSse('public-summary', '{invalid');
      emitSse(
        'public-summary',
        JSON.stringify({
          updatedAt: '2026-12-25T15:05:00Z',
          totalZones: 1,
          normalZones: 1,
          atRiskZones: 0,
          outOfServiceZones: 0,
          scheduledCutZones: 0,
          activeAlertsCount: 0,
          totalInflowM3h: 500,
          totalOutflowM3h: 480,
          totalInflowLs: 138.9,
          totalOutflowLs: 133.3,
          zones: [],
          activeAlerts: [],
          activeCuts: []
        })
      );
    });
    expect(screen.queryByRole('status')).not.toBeInTheDocument();
    expect(screen.getByText('500 m³/h')).toBeInTheDocument();

    unmount();
    expect(wasClosed).toBe(true);
  });

  it('renders decoupled cuts and alerts view using live zone name and hiding completed cuts in history', async () => {
    stubFetch(async (url) => {
      const target = String(url);
      if (target.includes('/api/v1/public/overview')) {
        return new Response(
          JSON.stringify({
            updatedAt: '2026-12-30T04:00:00Z',
            totalZones: 1,
            normalZones: 0,
            atRiskZones: 0,
            outOfServiceZones: 1,
            scheduledCutZones: 0,
            activeAlertsCount: 1,
            totalInflowM3h: 400,
            totalOutflowM3h: 450,
            totalInflowLs: 111.1,
            totalOutflowLs: 125.0,
            zones: [
              {
                id: 'z1',
                code: 'ZONE-CENTRO',
                name: 'Sector Tanque Central',
                tankId: 't1',
                polygonGeoJson: '{}',
                status: 'OUT_OF_SERVICE',
                activeAlertsCount: 1,
                updatedAt: '2026-12-30T04:00:00Z'
              }
            ],
            tanks: [],
            activeAlerts: [
              {
                id: 'a1',
                zoneId: 'z1',
                zoneCode: 'ZONE-CENTRO',
                zoneName: 'Centro - Av. 7 de Marzo',
                severity: 'CRITICAL',
                status: 'OPEN',
                derivedZoneStatus: 'OUT_OF_SERVICE',
                publicMessage: 'Sin suministro en sector centro',
                openedAt: '2026-12-30T03:55:00Z',
                resolvedAt: null
              }
            ],
            activeCuts: []
          }),
          { status: 200 }
        );
      }
      return new Response(
        JSON.stringify({
          items: [
            {
              id: 'c1',
              zoneId: 'z1',
              zoneCode: 'ZONE-CENTRO',
              zoneName: 'Sector Tanque Central',
              startsAt: '2026-12-30T16:00:00Z',
              endsAt: '2026-12-30T18:00:00Z',
              reason: 'Reparación cañería',
              status: 'SCHEDULED'
            },
            {
              id: 'c2',
              zoneId: 'z1',
              zoneCode: 'ZONE-CENTRO',
              zoneName: 'Sector Tanque Central',
              startsAt: '2026-12-26T04:00:00Z',
              endsAt: '2026-12-26T08:00:00Z',
              reason: 'Mantenimiento finalizado',
              status: 'COMPLETED'
            }
          ],
          page: 0,
          size: 20,
          totalElements: 2
        }),
        { status: 200 }
      );
    });
    renderRoutes('/cuts');
    await waitFor(() =>
      expect(screen.getByText('Sin suministro en sector centro')).toBeInTheDocument()
    );
    expect(screen.getAllByText('Sector Tanque Central').length).toBeGreaterThanOrEqual(2);
    expect(screen.queryByText('Centro - Av. 7 de Marzo')).not.toBeInTheDocument();
    expect(screen.getByText('Reparación cañería')).toBeInTheDocument();
    expect(screen.getByText('Cortes finalizados')).toBeInTheDocument();
    expect(screen.getByText('Crítica')).toBeInTheDocument();
  });

  it('renders decoupled flow view with range tabs and live chips', async () => {
    mockPublicEndpoints();
    renderRoutes('/flow');
    await waitFor(() => expect(screen.getByText('400 m³/h')).toBeInTheDocument());
    expect(screen.getByText('450 m³/h')).toBeInTheDocument();
    expect(screen.getByText(/Actual · /)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('tab', { name: '7 días' }));
    expect(screen.getByRole('tab', { name: '7 días' })).toHaveAttribute('aria-selected', 'true');
  });

  it('shows unified ErrorState instead of stacked banners when overview fails', async () => {
    spyOn(globalThis, 'fetch').mockResolvedValue(new Response('{}', { status: 503 }));
    renderRoutes('/');
    await waitFor(
      () =>
        expect(
          screen.getByRole('heading', { name: 'Servicio temporalmente no disponible' })
        ).toBeInTheDocument(),
      { timeout: 6000 }
    );
    expect(screen.getByText('503')).toBeInTheDocument();
    expect(screen.queryByText(/Reconectando/i)).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Reintentar' })).toBeInTheDocument();
  }, 10_000);

  it('shows timeout ErrorState when backend aborts after timeout', async () => {
    const abortErr = new Error('aborted');
    abortErr.name = 'AbortError';
    spyOn(globalThis, 'fetch').mockRejectedValue(abortErr);
    renderRoutes('/');
    await waitFor(
      () =>
        expect(
          screen.getByRole('heading', { name: 'La consulta tardó demasiado' })
        ).toBeInTheDocument(),
      { timeout: 6000 }
    );
    expect(screen.queryByText(/Reconectando/i)).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Reintentar' })).toBeInTheDocument();
  }, 10_000);
});
