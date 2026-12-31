import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, mock } from 'bun:test';
import { HelpPage } from '../../src/pages/HelpPage';
import { NotFoundPage } from '../../src/pages/NotFoundPage';
import { RecoveryPage } from '../../src/pages/RecoveryPage';
import { renderWithProviders } from '../fixtures/internalMocks';
import { stubFetch } from '../utils';

afterEach(() => {
  cleanup();
  mock.restore();
  mock.clearAllMocks();
});

describe('RecoveryPage, HelpPage, and NotFoundPage', () => {
  it('validates and submits account recovery requests without exposing backend details', async () => {
    stubFetch(async (url) => {
      if (String(url).includes('/auth/recovery')) {
        return new Response(JSON.stringify({ status: 'ACCEPTED' }), { status: 202 });
      }
      return new Response('{}', { status: 401 });
    });

    renderWithProviders(<RecoveryPage />);
    fireEvent.click(screen.getByRole('button', { name: 'Solicitar recuperación' }));
    expect(
      screen.getByText('Ingresá tu correo electrónico o DNI para continuar.')
    ).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Correo electrónico o DNI'), {
      target: { value: 'vecino@example.com' }
    });
    fireEvent.click(screen.getByRole('button', { name: 'Solicitar recuperación' }));
    await waitFor(() =>
      expect(screen.getByText(/no se envían correos reales/i)).toBeInTheDocument()
    );
  });

  it('shows a Spanish error message when recovery fails', async () => {
    stubFetch(async () => new Response('{}', { status: 500 }));
    renderWithProviders(<RecoveryPage />);
    fireEvent.change(screen.getByLabelText('Correo electrónico o DNI'), {
      target: { value: '30111222' }
    });
    fireEvent.click(screen.getByRole('button', { name: 'Solicitar recuperación' }));
    await waitFor(() => expect(screen.getByRole('alert')).toBeInTheDocument());
  });

  it('renders HelpPage and NotFoundPage with navigation links', () => {
    const { unmount } = renderWithProviders(<HelpPage />);
    expect(screen.getByRole('heading', { name: 'Ayuda para usar el portal' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Crear cuenta' })).toHaveAttribute('href', '/accounts');
    unmount();

    renderWithProviders(<NotFoundPage />);
    expect(screen.getByText('404')).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Página no encontrada' })).toBeInTheDocument();
  });
});
