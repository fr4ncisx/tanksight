import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, mock } from 'bun:test';
import { CrewPage } from '../../src/pages/CrewPage';
import { renderWithProviders } from '../fixtures/internalMocks';
import { stubFetch } from '../utils';

afterEach(() => {
  cleanup();
  mock.restore();
  mock.clearAllMocks();
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
});

describe('CrewPage', () => {
  it('restricts anonymous users and lets crew start and resolve assignments', async () => {
    const { unmount } = renderWithProviders(<CrewPage />);
    expect(screen.getByRole('heading', { name: 'Acceso restringido' })).toBeInTheDocument();
    expect(
      screen.getByText(/reservada para cuentas de cuadrilla o administración/i)
    ).toBeInTheDocument();
    unmount();

    document.cookie = 'XSRF-TOKEN=ok; path=/';
    const fetchSpy = stubFetch(async (url, init) => {
      const target = String(url);
      if (target.includes('/auth/me')) {
        return new Response(
          JSON.stringify({
            id: 'c1',
            email: 'crew@tanksight.localhost',
            fullName: 'Cuadrilla 1',
            roles: ['CREW'],
            customerNumber: null,
            enabled: true
          }),
          { status: 200 }
        );
      }
      if (init?.method === 'POST') {
        return new Response('{}', { status: 200 });
      }
      return new Response(
        JSON.stringify({
          items: [
            {
              id: 'asg-1',
              complaintId: 'comp-9',
              status: 'ASSIGNED',
              resolutionNotes: null,
              createdAt: '2026-12-25T15:00:00Z',
              addressSnapshot: 'Av. 7 de Marzo 1840',
              zoneCode: 'ZONE-CENTRO',
              categoryName: 'Sin agua',
              complaintDescription: 'Corte en manzana sur'
            }
          ],
          page: 0,
          size: 50,
          totalElements: 1
        }),
        { status: 200 }
      );
    });

    renderWithProviders(<CrewPage />);
    await waitFor(() => expect(screen.getByText('Av. 7 de Marzo 1840')).toBeInTheDocument());
    expect(screen.getByText('Corte en manzana sur')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Iniciar trabajo' }));
    fireEvent.change(screen.getByLabelText('Nota de intervención (opcional)'), {
      target: { value: 'Llave maestra ajustada' }
    });
    fireEvent.click(screen.getByRole('button', { name: 'Marcar resuelto' }));
    await waitFor(() =>
      expect(
        fetchSpy.mock.calls.some(
          (c) =>
            String(c[0]).includes('/api/v1/crew/assignments/') &&
            c[1]?.method === 'PATCH' &&
            String(c[1]?.body ?? '').includes('Llave maestra ajustada')
        )
      ).toBe(true)
    );
  });
});
