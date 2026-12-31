import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, mock } from 'bun:test';
import { Route, Routes } from 'react-router-dom';
import { CitizenPage } from '../../src/pages/CitizenPage';
import { LoginPage } from '../../src/pages/LoginPage';
import { RegisterPage } from '../../src/pages/RegisterPage';
import { createOperatorEventSourceMock, renderWithProviders } from '../fixtures/internalMocks';
import { stubFetch } from '../utils';

globalThis.EventSource = createOperatorEventSourceMock();

afterEach(() => {
  cleanup();
  mock.restore();
  mock.clearAllMocks();
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
});

describe('CitizenPage', () => {
  it('supports login error, verify -> register -> login, and complaint submission', async () => {
    stubFetch(async (url, init) => {
      const target = String(url);
      if (target.includes('/public/complaint-categories')) {
        return new Response(
          JSON.stringify([{ id: 'cat-1', code: 'NO_WATER', name: 'Sin agua', description: 'd' }]),
          { status: 200 }
        );
      }
      if (target.includes('/auth/login')) {
        const body = String(init?.body ?? '');
        if (body.includes('bad@')) {
          return new Response(
            JSON.stringify({ code: 'INVALID_CREDENTIALS', detail: 'Inválidas' }),
            { status: 401 }
          );
        }
        document.cookie = 'XSRF-TOKEN=ok; path=/';
        return new Response(JSON.stringify({ id: 'u1' }), { status: 200 });
      }
      if (target.includes('/auth/customers/lookup')) {
        return new Response(
          JSON.stringify({
            status: 'AVAILABLE',
            firstName: 'J****',
            lastName: 'P****',
            dni: '30***222',
            streetName: 'Av. ****',
            streetNumber: '18**',
            sectorCode: 'ZONE-CENTRO'
          }),
          { status: 200 }
        );
      }
      if (target.includes('/auth/identity/verify')) {
        return new Response(JSON.stringify({ verificationToken: 'vt-1' }), { status: 200 });
      }
      if (target.includes('/auth/register')) {
        return new Response(JSON.stringify({ id: 'u1' }), { status: 201 });
      }
      if (target.includes('/auth/me')) {
        return new Response(
          JSON.stringify({
            id: 'u1',
            email: 'c@example.com',
            fullName: 'Juan',
            roles: ['CITIZEN'],
            customerNumber: 'ST-1',
            address: 'Av 7 de Marzo 100',
            zoneCode: 'ZONE-CENTRO',
            enabled: true
          }),
          { status: 200 }
        );
      }
      if (target.includes('/public/overview')) {
        return new Response(
          JSON.stringify({
            updatedAt: '2026-12-26T10:00:00Z',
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
            zones: [
              {
                id: 'z1',
                code: 'ZONE-CENTRO',
                name: 'Centro - Av. 7 de Marzo',
                polygonGeoJson: '{}',
                status: 'NORMAL',
                activeAlertsCount: 0,
                updatedAt: '2026-12-26T10:00:00Z'
              }
            ],
            activeAlerts: [],
            activeCuts: []
          }),
          { status: 200 }
        );
      }
      if (target.includes('/citizen/complaints') && init?.method === 'POST') {
        return new Response(JSON.stringify({ id: 'comp-1' }), { status: 201 });
      }
      const isPage1 = target.includes('page=1');
      return new Response(
        JSON.stringify({
          items: [
            {
              id: isPage1 ? 'comp-2' : 'comp-1',
              customerNumber: 'ST-1',
              addressSnapshot: 'Av 7 de Marzo 100',
              zoneCode: 'ZONE-CENTRO',
              categoryName: 'Sin agua',
              description: isPage1 ? 'Segundo reclamo' : 'Corte total',
              status: 'NEW',
              createdAt: '2026-12-25T15:00:00Z'
            }
          ],
          page: isPage1 ? 1 : 0,
          size: 6,
          totalElements: 12
        }),
        { status: 200 }
      );
    });

    renderWithProviders(
      <Routes>
        <Route path="/" element={<LoginPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/citizen" element={<CitizenPage />} />
      </Routes>
    );
    fireEvent.click(screen.getByRole('button', { name: 'Iniciar sesión' }));
    expect(
      screen.getByText('Ingresá tu correo electrónico o DNI para continuar.')
    ).toBeInTheDocument();
    expect(screen.getByText('Ingresá tu contraseña para iniciar sesión.')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Correo electrónico o DNI'), {
      target: { value: 'bad@example.com' }
    });
    fireEvent.change(screen.getByLabelText('Contraseña'), { target: { value: 'wrong' } });
    fireEvent.click(screen.getByRole('button', { name: 'Iniciar sesión' }));
    await waitFor(() =>
      expect(
        screen.getByText(
          'El correo, DNI o la contraseña no son correctos. Revisá los datos e intentá de nuevo.'
        )
      ).toBeInTheDocument()
    );

    fireEvent.click(screen.getByRole('link', { name: 'Crear cuenta' }));
    fireEvent.change(screen.getByLabelText(/Número de cliente/i), {
      target: { value: '10000101' }
    });
    fireEvent.blur(screen.getByLabelText(/Número de cliente/i));
    await waitFor(() => expect(screen.getByLabelText('Nombre')).toHaveValue('J****'));
    fireEvent.change(screen.getByLabelText('Día'), { target: { value: '01' } });
    fireEvent.change(screen.getByLabelText('Mes'), { target: { value: '01' } });
    fireEvent.change(screen.getByLabelText('Año'), { target: { value: '1990' } });
    fireEvent.change(screen.getByLabelText(/^Correo electrónico/i), {
      target: { value: 'c@example.com' }
    });
    fireEvent.change(screen.getByLabelText(/Confirmar correo electrónico/i), {
      target: { value: 'c@example.com' }
    });
    fireEvent.change(screen.getByLabelText(/Teléfono celular/i), {
      target: { value: '3425123456' }
    });
    fireEvent.change(screen.getByLabelText(/^Contraseña/i), {
      target: { value: 'StrongPass2026!' }
    });
    fireEvent.change(screen.getByLabelText(/Confirmar contraseña/i), {
      target: { value: 'Mismatch2026!' }
    });
    expect(screen.getByText('Las contraseñas no coinciden.')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Crear cuenta' }));
    expect(
      screen.getByText('Revisá los campos marcados antes de crear tu cuenta.')
    ).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/Confirmar contraseña/i), {
      target: { value: 'StrongPass2026!' }
    });
    fireEvent.click(screen.getByRole('checkbox', { name: /Condiciones de uso/i }));
    fireEvent.click(screen.getByRole('checkbox', { name: /datos ingresados son correctos/i }));
    fireEvent.click(screen.getByRole('button', { name: 'Crear cuenta' }));
    await waitFor(() =>
      expect(screen.getByRole('button', { name: 'Iniciar sesión' })).toBeInTheDocument()
    );

    fireEvent.change(screen.getByLabelText('Contraseña'), {
      target: { value: 'StrongPass2026!' }
    });
    fireEvent.click(screen.getByRole('button', { name: 'Iniciar sesión' }));
    await waitFor(() =>
      expect(screen.getByRole('heading', { name: 'Nuevo reclamo' })).toBeInTheDocument()
    );
    await waitFor(() =>
      expect(screen.getByRole('button', { name: 'Cargar más reclamos' })).toBeInTheDocument()
    );
    fireEvent.click(screen.getByRole('button', { name: 'Cargar más reclamos' }));
    await waitFor(() => expect(screen.getByText('Segundo reclamo')).toBeInTheDocument());

    await waitFor(() =>
      expect(screen.getByRole('option', { name: 'Sin agua' })).toBeInTheDocument()
    );
    fireEvent.click(screen.getByRole('button', { name: 'Enviar reclamo' }));
    expect(
      screen.getByText('Elegí el tipo de problema para poder derivar tu reclamo.')
    ).toBeInTheDocument();
    expect(
      screen.getByText('Contanos brevemente qué está pasando con tu servicio.')
    ).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText('Categoría'), { target: { value: 'cat-1' } });
    fireEvent.change(screen.getByLabelText('Descripción del problema'), {
      target: { value: 'Corte total desde ayer' }
    });
    fireEvent.click(screen.getByRole('button', { name: 'Enviar reclamo' }));
    await waitFor(() => expect(screen.getByText('Reclamo registrado.')).toBeInTheDocument());
  });

  it('shows non-citizen notice for internal roles', async () => {
    document.cookie = 'XSRF-TOKEN=ok; path=/';
    stubFetch(async (url) => {
      if (String(url).includes('/auth/me')) {
        return new Response(
          JSON.stringify({
            id: 'op1',
            email: 'op@tanksight.localhost',
            fullName: 'Operador',
            roles: ['OPERATOR'],
            customerNumber: null,
            enabled: true
          }),
          { status: 200 }
        );
      }
      return new Response('[]', { status: 200 });
    });
    renderWithProviders(<CitizenPage />);
    await waitFor(() =>
      expect(screen.getByText(/menú superior para ir a tu panel/i)).toBeInTheDocument()
    );
  });
});
