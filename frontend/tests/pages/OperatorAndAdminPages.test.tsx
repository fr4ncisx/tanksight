import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, mock } from 'bun:test';
import { AdminPage } from '../../src/pages/AdminPage';
import { OperatorPage } from '../../src/pages/OperatorPage';
import { createOperatorEventSourceMock, renderWithProviders } from '../fixtures/internalMocks';
import { stubFetch } from '../utils';

mock.module('../../src/components/ZoneMap', () => ({
  ZoneMap: () => <div role="region" aria-label="Mapa de cisternas y sectores" />
}));

globalThis.EventSource = createOperatorEventSourceMock();

afterEach(() => {
  cleanup();
  mock.restore();
  mock.clearAllMocks();
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
});

describe('OperatorPage and AdminPage', () => {
  it('runs operator actions and admin simulator controls', async () => {
    document.cookie = 'XSRF-TOKEN=ok; path=/';
    const fetchSpy = stubFetch(async (url, init) => {
      const target = String(url);
      if (target.includes('/auth/me')) {
        return new Response(
          JSON.stringify({
            id: 'a1',
            email: 'admin@tanksight.localhost',
            fullName: 'Admin',
            roles: ['ADMIN'],
            customerNumber: null,
            enabled: true
          }),
          { status: 200 }
        );
      }
      if (target.includes('/operator/crews')) {
        return new Response(
          JSON.stringify([{ id: 'crew-1', fullName: 'Cuadrilla Norte' }]),
          { status: 200 }
        );
      }
      if (target.includes('/public/overview')) {
        return new Response(
          JSON.stringify({
            updatedAt: '2026-12-25T15:00:00Z',
            totalZones: 1,
            normalZones: 1,
            atRiskZones: 0,
            outOfServiceZones: 0,
            scheduledCutZones: 0,
            activeAlertsCount: 0,
            totalInflowM3h: 100,
            totalOutflowM3h: 95,
            totalInflowLs: 27.8,
            totalOutflowLs: 26.4,
            zones: [],
            tanks: [
              {
                id: 't1',
                code: 'ST-T01',
                name: 'Tanque Central · Cisterna Norte',
                latitude: -31.66,
                longitude: -60.77,
                dataConfidence: 'VERIFIED'
              }
            ],
            activeAlerts: [],
            activeCuts: []
          }),
          { status: 200 }
        );
      }
      if (target.includes('/admin/users')) {
        return new Response(
          JSON.stringify({
            items: [
              {
                id: 'crew-1',
                email: 'crew@tanksight.localhost',
                fullName: 'Cuadrilla Norte',
                roles: ['CREW'],
                customerNumber: null,
                enabled: true
              }
            ],
            page: 0,
            size: 50,
            totalElements: 1
          }),
          { status: 200 }
        );
      }
      if (target.includes('/operator/complaints')) {
        if (init?.method === 'POST') {
          return new Response('{}', { status: 200 });
        }
        return new Response(
          JSON.stringify({
            items: [
              {
                id: 'c-new',
                customerNumber: 'ST-1',
                addressSnapshot: 'Dir 1',
                zoneCode: 'ZONE-NORTE',
                categoryName: 'Baja presión',
                description: 'Poca agua',
                status: 'NEW'
              },
              {
                id: 'c-res',
                customerNumber: 'ST-2',
                addressSnapshot: 'Dir 2',
                zoneCode: 'ZONE-NORTE',
                categoryName: 'Sin agua',
                description: 'Reparado',
                status: 'RESOLVED'
              }
            ],
            page: 0,
            size: 50,
            totalElements: 2
          }),
          { status: 200 }
        );
      }
      if (target.includes('/operator/dashboard')) {
        return new Response(
          JSON.stringify({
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
            tanks: [],
            alerts: [],
            activeCuts: []
          }),
          { status: 200 }
        );
      }
      if (target.includes('/admin/simulator/scenarios') && !init?.method) {
        return new Response(
          JSON.stringify({
            scenario: 'NORMAL',
            targetTankCode: null,
            tickMs: 5000,
            totalTicksExecuted: 2
          }),
          { status: 200 }
        );
      }
      if (target.includes('/admin/alert-rules')) {
        return new Response(
          JSON.stringify({
            items: [
              {
                id: 'r1',
                ruleType: 'CRITICAL_LEVEL',
                thresholdValue: 20,
                confirmationReadings: 2,
                severity: 'CRITICAL',
                enabled: true
              }
            ],
            page: 0,
            size: 50,
            totalElements: 1
          }),
          { status: 200 }
        );
      }
      return new Response('{}', { status: 200 });
    });

    renderWithProviders(<OperatorPage />);
    await waitFor(() =>
      expect(screen.getByRole('cell', { name: 'CIST-NORTE' })).toBeInTheDocument()
    );
    fireEvent.click(screen.getByRole('button', { name: 'Reconocer' }));
    fireEvent.click(screen.getByRole('button', { name: 'Resolver' }));
    await waitFor(() =>
      expect(screen.getByRole('option', { name: 'Cuadrilla Norte' })).toBeInTheDocument()
    );
    fireEvent.change(screen.getByLabelText('Cuadrilla para asignación'), {
      target: { value: 'crew-1' }
    });
    fireEvent.click(screen.getByRole('button', { name: 'En revisión' }));
    fireEvent.click(screen.getByRole('button', { name: 'Asignar a cuadrilla' }));
    fireEvent.click(screen.getByRole('button', { name: 'Cerrar' }));
    fireEvent.change(screen.getByLabelText('Zona'), { target: { value: 'z1' } });
    fireEvent.change(screen.getByLabelText('Inicio'), { target: { value: '2026-12-26T10:00' } });
    fireEvent.change(screen.getByLabelText('Fin'), { target: { value: '2026-12-26T12:00' } });
    fireEvent.change(screen.getByLabelText('Motivo'), { target: { value: 'Mantenimiento' } });
    fireEvent.click(screen.getByRole('button', { name: 'Programar corte' }));

    renderWithProviders(<AdminPage />);
    await waitFor(() => expect(screen.getByText('Nivel crítico de reserva')).toBeInTheDocument());
    fireEvent.change(screen.getByLabelText('Escenario'), { target: { value: 'TANK_DRAIN' } });
    await waitFor(() =>
      expect(screen.getByRole('option', { name: /ST-T01/ })).toBeInTheDocument()
    );
    fireEvent.change(screen.getByLabelText('Tanque objetivo (opcional)'), {
      target: { value: 'ST-T01' }
    });
    fireEvent.click(screen.getByRole('button', { name: 'Aplicar escenario' }));
    fireEvent.click(screen.getByRole('button', { name: 'Ejecutar lectura' }));

    await waitFor(() =>
      expect(fetchSpy.mock.calls.some((c) => String(c[0]).includes('/admin/simulator/tick'))).toBe(
        true
      )
    );
  });

  it('restricts anonymous access on operator and admin pages', () => {
    const { unmount } = renderWithProviders(<OperatorPage />);
    expect(screen.getByRole('heading', { name: 'Acceso restringido' })).toBeInTheDocument();
    expect(
      screen.getByText(/reservada para cuentas de operación o administración/i)
    ).toBeInTheDocument();
    unmount();
    renderWithProviders(<AdminPage />);
    expect(screen.getByRole('heading', { name: 'Acceso restringido' })).toBeInTheDocument();
    expect(screen.getByText(/reservada para cuentas de administración/i)).toBeInTheDocument();
  });
});
