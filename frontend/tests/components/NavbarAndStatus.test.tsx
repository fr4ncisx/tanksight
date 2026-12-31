import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, mock, spyOn } from 'bun:test';
import { AuthProvider, useAuth } from '../../src/auth/AuthContext';
import { Navbar } from '../../src/components/Navbar';
import { ServiceConditionBadge, StatusBadge } from '../../src/components/StatusBadge';
import { stubFetch } from '../utils';

afterEach(() => {
  cleanup();
  globalThis.localStorage?.clear();
  mock.restore();
  mock.clearAllMocks();
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
});

function wrap(ui: React.ReactElement, initialEntries?: string[]) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <AuthProvider>
        <MemoryRouter initialEntries={initialEntries}>{ui}</MemoryRouter>
      </AuthProvider>
    </QueryClientProvider>
  );
}

describe('StatusBadge', () => {
  it('renders accessible labels for all four service statuses and six service conditions', () => {
    render(
      <div>
        <StatusBadge status="NORMAL" />
        <StatusBadge status="AT_RISK" />
        <StatusBadge status="OUT_OF_SERVICE" />
        <StatusBadge status="SCHEDULED_CUT" />
        <ServiceConditionBadge condition="NORMAL_PRESSURE" />
        <ServiceConditionBadge condition="LOW_PRESSURE" />
        <ServiceConditionBadge condition="SUPPLY_OUTAGE" />
        <ServiceConditionBadge condition="EXTERNAL_FAULT" />
        <ServiceConditionBadge condition="OTHER_FAULT" />
      </div>
    );
    expect(screen.getByText('Normal')).toBeInTheDocument();
    expect(screen.getByText('En riesgo')).toBeInTheDocument();
    expect(screen.getByText('Sin servicio')).toBeInTheDocument();
    expect(screen.getAllByText('Corte programado').length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText('Presión normal')).toBeInTheDocument();
    expect(screen.getByText('Baja presión')).toBeInTheDocument();
    expect(screen.getByText('Corte de suministro')).toBeInTheDocument();
    expect(screen.getByText('Falla externa')).toBeInTheDocument();
    expect(screen.getByText('Otra falla')).toBeInTheDocument();
  });
});

describe('Navbar and AuthProvider', () => {
  it('throws when useAuth is used outside AuthProvider', () => {
    function Broken() {
      useAuth();
      return null;
    }
    expect(() => render(<Broken />)).toThrow('useAuth must be used inside AuthProvider');
  });

  it('opens guided dropdown menus, closes on Escape, toggles theme, and logs out', async () => {
    document.cookie = 'XSRF-TOKEN=tok-1; path=/';
    const onToggle = mock();
    spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            id: 'u1',
            email: 'admin@tanksight.localhost',
            fullName: 'Admin Demo',
            roles: ['ADMIN'],
            customerNumber: null,
            enabled: true
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        )
      )
      .mockResolvedValueOnce(new Response(null, { status: 204 }));

    wrap(<Navbar showThemeToggle darkMode={false} onToggleDarkMode={onToggle} />, ['/operator']);

    expect(screen.getAllByRole('link', { name: 'Estado de red' }).length).toBeGreaterThan(0);
    expect(screen.getAllByRole('link', { name: 'Cortes y alertas' }).length).toBeGreaterThan(0);
    expect(screen.queryByRole('link', { name: 'Caudales' })).not.toBeInTheDocument();
    expect(screen.getAllByRole('link', { name: 'Ayuda' }).length).toBeGreaterThan(0);
    expect(screen.queryByRole('button', { name: 'Monitoreo' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Servicios' })).not.toBeInTheDocument();

    await waitFor(() =>
      expect(screen.getByRole('button', { name: /Admin Demo/i })).toBeInTheDocument()
    );

    const operationsTrigger = screen.getByRole('button', { name: 'Operación' });
    fireEvent.click(operationsTrigger);
    expect(screen.getByRole('menuitem', { name: /Panel operativo/i })).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: /Caudales/i })).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: /Equipo de campo/i })).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: /Administración/i })).toBeInTheDocument();

    fireEvent.keyDown(document, { key: 'Escape' });
    expect(screen.queryByRole('menuitem', { name: /Panel operativo/i })).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Admin Demo/i }));
    expect(screen.getByRole('menuitem', { name: 'Administración' })).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: 'Panel operativo' })).toBeInTheDocument();
    expect(screen.getByRole('menuitem', { name: 'Equipo de campo' })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Activar modo oscuro' }));
    expect(onToggle).toHaveBeenCalledTimes(1);

    fireEvent.click(screen.getByRole('button', { name: 'Abrir menú' }));
    expect(screen.getByRole('button', { name: 'Cerrar menú' })).toBeInTheDocument();

    const header = screen.getByRole('banner');
    expect(header.className).not.toContain('is-scrolled');
    Object.defineProperty(window, 'scrollY', { value: 48, configurable: true });
    fireEvent.scroll(window);
    expect(header.className).toContain('is-scrolled');
    Object.defineProperty(window, 'scrollY', { value: 0, configurable: true });
    fireEvent.scroll(window);
    expect(header.className).not.toContain('is-scrolled');

    fireEvent.click(screen.getByRole('menuitem', { name: 'Cerrar sesión' }));
    await waitFor(() =>
      expect(screen.getAllByRole('link', { name: 'Ingresar' }).length).toBeGreaterThan(0)
    );
  });

  it('shows notification bell with unread notices for a home zone and marks them read', async () => {
    document.cookie = 'XSRF-TOKEN=ok; path=/';
    stubFetch(async (url) => {
      if (String(url).includes('/auth/me')) {
        return new Response(
          JSON.stringify({
            id: 'u-home',
            email: 'vecino@example.com',
            fullName: 'Lucia Fernandez',
            roles: ['CITIZEN'],
            customerNumber: '10000101',
            address: 'Av. 7 de Marzo 1840',
            zoneCode: 'ZONE-CENTRO',
            enabled: true
          }),
          { status: 200 }
        );
      }
      return new Response(
        JSON.stringify({
          updatedAt: '2026-12-26T10:00:00Z',
          totalZones: 1,
          normalZones: 0,
          atRiskZones: 0,
          outOfServiceZones: 1,
          scheduledCutZones: 0,
          activeAlertsCount: 1,
          zones: [
            {
              id: 'z1',
              code: 'ZONE-CENTRO',
              name: 'Centro',
              polygonGeoJson: '{}',
              status: 'OUT_OF_SERVICE',
              activeAlertsCount: 1,
              updatedAt: '2026-12-26T10:00:00Z'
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
              publicMessage: 'Turbiedad detectada en tu sector',
              openedAt: '2026-12-26T09:00:00Z',
              resolvedAt: null
            }
          ],
          activeCuts: []
        }),
        { status: 200 }
      );
    });

    wrap(<Navbar />);
    const bell = await screen.findByRole('button', { name: /Avisos oficiales \(1 sin leer\)/i });
    fireEvent.click(bell);
    expect(screen.getByText('Turbiedad detectada en tu sector')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Marcar leídos' }));
    await waitFor(() =>
      expect(screen.getByRole('button', { name: 'Avisos oficiales' })).toBeInTheDocument()
    );
  });

  it('handles failed /auth/me lookup gracefully and hides Operación from anonymous users', async () => {
    document.cookie = 'XSRF-TOKEN=expired; path=/';
    spyOn(globalThis, 'fetch').mockResolvedValueOnce(new Response('{}', { status: 401 }));

    wrap(<Navbar />);

    await waitFor(() =>
      expect(screen.getAllByRole('link', { name: 'Ingresar' }).length).toBeGreaterThan(0)
    );

    expect(screen.queryByRole('button', { name: 'Operación' })).not.toBeInTheDocument();
    expect(screen.getAllByRole('link', { name: 'Ayuda' }).length).toBeGreaterThan(0);
  });
});
