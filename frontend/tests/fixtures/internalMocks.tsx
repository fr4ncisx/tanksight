import type { ReactElement } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../src/auth/AuthContext';

export function createOperatorEventSourceMock() {
  return class {
    addEventListener(type: string, fn: (e: MessageEvent<string>) => void) {
      if (type === 'operator-dashboard') {
        fn({
          data: JSON.stringify({
            updatedAt: '2026-12-25T15:00:00Z',
            summary: {
              updatedAt: '2026-12-25T15:00:00Z',
              totalZones: 1,
              normalZones: 1,
              atRiskZones: 0,
              outOfServiceZones: 0,
              scheduledCutZones: 0,
              activeAlertsCount: 1,
              totalInflowM3h: 100,
              totalOutflowM3h: 120,
              totalInflowLs: 27.8,
              totalOutflowLs: 33.3,
              zones: [
                {
                  id: 'z1',
                  code: 'ZONE-NORTE',
                  name: 'Zona Norte',
                  polygonGeoJson: '{}',
                  status: 'AT_RISK',
                  activeAlertsCount: 1,
                  updatedAt: '2026-12-25T15:00:00Z'
                }
              ],
              activeAlerts: [],
              activeCuts: []
            },
            tanks: [
              {
                id: 't1',
                code: 'CIST-NORTE',
                name: 'Cisterna Norte',
                latitude: -31.6,
                longitude: -60.7,
                maxHeightMeters: 6,
                maxCapacityM3: 1000,
                inflowM3h: 100,
                outflowM3h: 120,
                inflowLs: 27.8,
                outflowLs: 33.3,
                levelMeters: 3,
                levelPct: 50,
                volumeM3: 500,
                etaMinutes: 1500,
                netFlowM3h: -20,
                dataConfidence: 'VERIFIED',
                sampledAt: '2026-12-25T15:00:00Z'
              }
            ],
            alerts: [
              {
                id: 'a1',
                scopeType: 'TANK',
                scopeId: 't1',
                tankCode: 'CIST-NORTE',
                zoneId: 'z1',
                zoneCode: 'ZONE-NORTE',
                zoneName: 'Zona Norte',
                ruleType: 'LOW_ETA',
                severity: 'WARNING',
                status: 'OPEN',
                observedValue: 150,
                thresholdValue: 180,
                message: 'ETA bajo',
                publicMessage: 'Baja reserva',
                openedAt: '2026-12-25T15:00:00Z',
                resolvedAt: null
              }
            ],
            activeCuts: []
          })
        } as MessageEvent<string>);
      }
    }
    close() {}
  } as unknown as typeof EventSource;
}

export function renderWithProviders(ui: ReactElement) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <AuthProvider>
        <MemoryRouter>{ui}</MemoryRouter>
      </AuthProvider>
    </QueryClientProvider>
  );
}
