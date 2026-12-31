import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, mock } from 'bun:test';
import { RegisterPage } from '../../src/pages/RegisterPage';
import { renderWithProviders } from '../fixtures/internalMocks';
import { stubFetch } from '../utils';

mock.module('../../src/components/LocationPickerMap', () => ({
  LocationPickerMap: ({
    onPickLocation
  }: {
    onPickLocation: (result: { lat: number; lng: number; zoneCode: string | null }) => void;
  }) => (
    <button
      type="button"
      onClick={() => onPickLocation({ lat: -31.678, lng: -60.761, zoneCode: 'ZONE-GRAL-PAZ' })}
    >
      Simular punto en General Paz
    </button>
  )
}));

afterEach(() => {
  cleanup();
  mock.restore();
  mock.clearAllMocks();
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
});

describe('RegisterPage error messages', () => {
  it('shows clear Spanish messages for verification and duplicate errors', async () => {
    stubFetch(async (url) => {
      const target = String(url);
      if (target.includes('/auth/me')) {
        return new Response('{}', { status: 401 });
      }
      if (target.includes('/auth/customers/lookup')) {
        return new Response(
          JSON.stringify({
            status: 'AVAILABLE',
            firstName: 'M****',
            lastName: 'G****',
            dni: '32***555',
            streetName: 'Ir****',
            streetNumber: '24**',
            sectorCode: 'ZONE-GRAL-PAZ'
          }),
          { status: 200 }
        );
      }
      if (target.includes('/auth/identity/verify')) {
        return new Response(
          JSON.stringify({
            code: 'IDENTITY_VERIFICATION_FAILED',
            detail: 'Identity data could not be verified'
          }),
          { status: 422 }
        );
      }
      return new Response('{}', { status: 200 });
    });

    renderWithProviders(<RegisterPage />);
    fireEvent.change(screen.getByLabelText(/Número de cliente/i), {
      target: { value: '10000102' }
    });
    fireEvent.blur(screen.getByLabelText(/Número de cliente/i));
    await waitFor(() => expect(screen.getByLabelText('Nombre')).toHaveValue('M****'));
    expect(screen.getByText(/Suministro N\.º 10000102 encontrado/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Cambiar número' })).toBeInTheDocument();
    expect(screen.getByLabelText('DNI (sin puntos)')).toHaveValue('32***555');
    expect(screen.getByLabelText('Calle')).toHaveValue('Ir****');
    expect(screen.getByLabelText('Altura')).toHaveValue('24**');

    fireEvent.change(screen.getByLabelText('Día'), { target: { value: '25' } });
    fireEvent.change(screen.getByLabelText('Mes'), { target: { value: '12' } });
    fireEvent.change(screen.getByLabelText('Año'), { target: { value: '1990' } });
    fireEvent.change(screen.getByLabelText(/^Correo electrónico/i), {
      target: { value: 'test@example.com' }
    });
    fireEvent.change(screen.getByLabelText(/Confirmar correo electrónico/i), {
      target: { value: 'test@example.com' }
    });
    fireEvent.change(screen.getByLabelText(/Teléfono celular/i), {
      target: { value: '3425123456' }
    });
    fireEvent.change(screen.getByLabelText(/^Contraseña/i), {
      target: { value: 'StrongPass2026!' }
    });
    fireEvent.change(screen.getByLabelText(/Confirmar contraseña/i), {
      target: { value: 'StrongPass2026!' }
    });
    fireEvent.click(screen.getByRole('checkbox', { name: /Condiciones de uso/i }));
    fireEvent.click(screen.getByRole('checkbox', { name: /datos ingresados son correctos/i }));
    fireEvent.click(screen.getByRole('button', { name: 'Crear cuenta' }));
    await waitFor(() =>
      expect(
        screen.getByText(
          'No pudimos validar tu identidad: el DNI, el nombre o la fecha de nacimiento no coinciden con el padrón. Revisalos e intentá de nuevo.'
        )
      ).toBeInTheDocument()
    );
    expect(screen.queryByText('Identity data could not be verified')).not.toBeInTheDocument();
  });

  it('shows recovery and login links when customer is already registered', async () => {
    stubFetch(async (url) => {
      const target = String(url);
      if (target.includes('/auth/me')) {
        return new Response('{}', { status: 401 });
      }
      if (target.includes('/auth/customers/lookup')) {
        return new Response(JSON.stringify({ status: 'ALREADY_REGISTERED' }), { status: 200 });
      }
      return new Response('{}', { status: 200 });
    });

    renderWithProviders(<RegisterPage />);
    fireEvent.change(screen.getByLabelText(/Número de cliente/i), {
      target: { value: '10000101' }
    });
    fireEvent.blur(screen.getByLabelText(/Número de cliente/i));
    await waitFor(() =>
      expect(
        screen.getByText('Este número de cliente ya tiene una cuenta registrada.')
      ).toBeInTheDocument()
    );
    expect(screen.getByRole('link', { name: 'Recuperar tu cuenta' })).toHaveAttribute(
      'href',
      '/recovery'
    );
    expect(screen.queryByLabelText('Nombre')).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Crear cuenta' })).not.toBeInTheDocument();
  });

  it('allows registering without a customer number in provisional mode', async () => {
    let verifyBody = '';
    let registerBody = '';
    stubFetch(async (url, init) => {
      const target = String(url);
      if (target.includes('/auth/me')) {
        return new Response('{}', { status: 401 });
      }
      if (target.includes('/auth/identity/verify')) {
        verifyBody = String(init?.body ?? '');
        return new Response(JSON.stringify({ verificationToken: 'vt-prov-1' }), { status: 200 });
      }
      if (target.includes('/auth/register')) {
        registerBody = String(init?.body ?? '');
        return new Response(
          JSON.stringify({
            id: 'u-prov',
            customerNumber: '91234567',
            verificationStatus: 'PENDING'
          }),
          { status: 201 }
        );
      }
      return new Response('{}', { status: 200 });
    });

    renderWithProviders(<RegisterPage />);
    fireEvent.click(screen.getByRole('button', { name: '¿No tenés número de cliente?' }));
    expect(screen.queryByLabelText(/Número de cliente/i)).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Volver' })).toBeInTheDocument();
    const simulateMapBtn = await screen.findByRole('button', {
      name: 'Simular punto en General Paz'
    });
    fireEvent.change(screen.getByLabelText(/^Nombre/i), { target: { value: 'Diego' } });
    fireEvent.change(screen.getByLabelText(/^Apellido/i), { target: { value: 'Navarro' } });
    fireEvent.change(screen.getByLabelText(/DNI \(sin puntos\)/i), {
      target: { value: '38555444' }
    });
    fireEvent.change(screen.getByLabelText('Día'), { target: { value: '14' } });
    fireEvent.change(screen.getByLabelText('Mes'), { target: { value: '07' } });
    fireEvent.change(screen.getByLabelText('Año'), { target: { value: '1994' } });
    fireEvent.change(screen.getByLabelText(/^Correo electrónico/i), {
      target: { value: 'diego@example.com' }
    });
    fireEvent.change(screen.getByLabelText(/Confirmar correo electrónico/i), {
      target: { value: 'diego@example.com' }
    });
    fireEvent.change(screen.getByLabelText(/Teléfono celular/i), {
      target: { value: '3425991122' }
    });
    fireEvent.change(screen.getByLabelText(/^Calle/i), { target: { value: 'San Martín' } });
    fireEvent.change(screen.getByLabelText(/^Altura/i), { target: { value: '1520' } });
    fireEvent.click(simulateMapBtn);
    expect(screen.getByText('Ubicación marcada: Barrio General Paz')).toBeInTheDocument();
    expect(screen.getByLabelText(/Barrio o zona/i)).toHaveValue('ZONE-GRAL-PAZ');
    fireEvent.change(screen.getByLabelText(/^Contraseña/i), {
      target: { value: 'StrongPass2026!' }
    });
    fireEvent.change(screen.getByLabelText(/Confirmar contraseña/i), {
      target: { value: 'StrongPass2026!' }
    });
    fireEvent.click(screen.getByRole('checkbox', { name: /Condiciones de uso/i }));
    fireEvent.click(screen.getByRole('checkbox', { name: /datos ingresados son correctos/i }));
    fireEvent.click(screen.getByRole('button', { name: 'Crear cuenta' }));

    await waitFor(() => expect(registerBody).toContain('"useVerifiedProfile":false'));
    expect(verifyBody).toContain('"provisional":true');
    expect(registerBody).toContain('"firstName":"Diego"');
    expect(registerBody).toContain('"sectorCode":"ZONE-GRAL-PAZ"');
  });

  it('shows a Spanish message when the account already exists', async () => {
    stubFetch(async (url) => {
      const target = String(url);
      if (target.includes('/auth/me')) {
        return new Response('{}', { status: 401 });
      }
      if (target.includes('/auth/customers/lookup')) {
        return new Response(
          JSON.stringify({
            status: 'AVAILABLE',
            firstName: 'L****',
            lastName: 'F****',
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
        return new Response(
          JSON.stringify({
            code: 'USER_ALREADY_EXISTS',
            detail: 'An account with this email or DNI already exists'
          }),
          { status: 409 }
        );
      }
      return new Response('{}', { status: 200 });
    });

    renderWithProviders(<RegisterPage />);
    fireEvent.change(screen.getByLabelText(/Número de cliente/i), {
      target: { value: '10000101' }
    });
    fireEvent.blur(screen.getByLabelText(/Número de cliente/i));
    await waitFor(() => expect(screen.getByLabelText('Nombre')).toHaveValue('L****'));
    fireEvent.change(screen.getByLabelText('Día'), { target: { value: '12' } });
    fireEvent.change(screen.getByLabelText('Mes'), { target: { value: '04' } });
    fireEvent.change(screen.getByLabelText('Año'), { target: { value: '1988' } });
    fireEvent.change(screen.getByLabelText(/^Correo electrónico/i), {
      target: { value: 'citizen@tanksight.localhost' }
    });
    fireEvent.change(screen.getByLabelText(/Confirmar correo electrónico/i), {
      target: { value: 'mismatch@tanksight.localhost' }
    });
    fireEvent.change(screen.getByLabelText(/Teléfono celular/i), {
      target: { value: '+54 9 342 512 3456' }
    });
    expect(screen.getByText('Los correos no coinciden. Revisalos.')).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText(/Confirmar correo electrónico/i), {
      target: { value: 'citizen@tanksight.localhost' }
    });
    fireEvent.change(screen.getByLabelText(/^Contraseña/i), {
      target: { value: 'StrongPass2026!' }
    });
    fireEvent.change(screen.getByLabelText(/Confirmar contraseña/i), {
      target: { value: 'StrongPass2026!' }
    });
    fireEvent.click(screen.getByRole('button', { name: 'Crear cuenta' }));
    expect(
      screen.getByText('Revisá los campos marcados antes de crear tu cuenta.')
    ).toBeInTheDocument();
    fireEvent.click(screen.getByRole('checkbox', { name: /Condiciones de uso/i }));
    fireEvent.click(screen.getByRole('checkbox', { name: /datos ingresados son correctos/i }));
    fireEvent.click(screen.getByRole('button', { name: 'Crear cuenta' }));
    await waitFor(() =>
      expect(
        screen.getByText(
          'Ya existe una cuenta con ese correo o DNI. Iniciá sesión o usá otro correo.'
        )
      ).toBeInTheDocument()
    );
    expect(
      screen.queryByText('An account with this email or DNI already exists')
    ).not.toBeInTheDocument();
  });

  it('supports optional profile fields, blur validation, and returning to customer lookup', async () => {
    stubFetch(async (url) => {
      if (String(url).includes('/auth/me')) {
        return new Response('{}', { status: 401 });
      }
      return new Response(
        JSON.stringify({
          updatedAt: '2026-12-30T10:00:00Z',
          totalZones: 0,
          normalZones: 0,
          atRiskZones: 0,
          outOfServiceZones: 0,
          scheduledCutZones: 0,
          activeAlertsCount: 0,
          totalInflowM3h: 0,
          totalOutflowM3h: 0,
          totalInflowLs: 0,
          totalOutflowLs: 0,
          zones: [],
          activeAlerts: [],
          activeCuts: []
        }),
        { status: 200 }
      );
    });

    renderWithProviders(<RegisterPage />);
    fireEvent.click(screen.getByRole('button', { name: '¿No tenés número de cliente?' }));

    const blurTargets = [
      /^Nombre/i,
      /^Apellido/i,
      /DNI \(sin puntos\)/i,
      'Día',
      'Mes',
      'Año',
      /^Correo electrónico/i,
      /Confirmar correo electrónico/i,
      /Teléfono celular/i,
      /^Calle/i,
      /^Altura/i,
      /Barrio o zona/i,
      /^Contraseña/i,
      /Confirmar contraseña/i
    ];
    for (const target of blurTargets) {
      fireEvent.blur(screen.getByLabelText(target));
    }

    fireEvent.change(screen.getByLabelText(/Piso \/ Depto/i), { target: { value: '2B' } });
    fireEvent.change(screen.getByLabelText(/Canal preferido/i), { target: { value: 'WHATSAPP' } });
    fireEvent.change(screen.getByLabelText(/Vínculo con el suministro/i), {
      target: { value: 'TENANT' }
    });
    fireEvent.change(screen.getByLabelText(/Tipo de conexión/i), {
      target: { value: 'COMMERCIAL' }
    });
    fireEvent.click(screen.getByRole('checkbox', { name: /recibir avisos/i }));
    fireEvent.change(screen.getByLabelText(/Barrio o zona/i), {
      target: { value: 'ZONE-CENTRO' }
    });

    expect(screen.getByLabelText(/Piso \/ Depto/i)).toHaveValue('2B');
    fireEvent.click(screen.getByRole('button', { name: 'Volver' }));
    expect(screen.getByLabelText(/Número de cliente/i)).toBeInTheDocument();
  });
});
