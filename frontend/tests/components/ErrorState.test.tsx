import { describe, expect, it, mock } from 'bun:test';
import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { ErrorState } from '../../src/components/ErrorState';
import { InfiniteListFooter } from '../../src/components/InfiniteListFooter';

describe('ErrorState', () => {
  it('renders 404 state with large emblem and navigation actions', () => {
    render(
      <MemoryRouter>
        <ErrorState
          kind="not-found"
          code="404"
          title="Página no encontrada"
          description="La dirección solicitada no existe."
          actionLabel="Volver al estado de red"
          actionTo="/"
          secondaryLabel="Ver cortes y alertas"
          secondaryTo="/cuts"
        />
      </MemoryRouter>
    );

    expect(screen.getByText('404')).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Página no encontrada' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Volver al estado de red' })).toHaveAttribute(
      'href',
      '/'
    );
    expect(screen.getByRole('link', { name: 'Ver cortes y alertas' })).toHaveAttribute(
      'href',
      '/cuts'
    );
  });

  it('renders compact error state with retry action', () => {
    const onRetry = mock(() => {});
    render(
      <MemoryRouter>
        <ErrorState
          kind="error"
          compact
          title="Error al cargar"
          description="Intentá nuevamente."
          onRetry={onRetry}
        />
      </MemoryRouter>
    );

    expect(screen.getByRole('alert')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Reintentar' }));
    expect(onRetry).toHaveBeenCalledTimes(1);
  });
});

describe('InfiniteListFooter', () => {
  it('shows load more button and triggers callback when next page exists', () => {
    const onLoadMore = mock(() => {});
    render(
      <InfiniteListFooter
        hasNextPage
        isFetchingNextPage={false}
        onLoadMore={onLoadMore}
        loadingLabel="Cargando..."
        loadMoreLabel="Cargar más"
        endLabel="Fin."
      />
    );

    fireEvent.click(screen.getByRole('button', { name: 'Cargar más' }));
    expect(onLoadMore).toHaveBeenCalledTimes(1);
  });

  it('shows spinner status while fetching next page', () => {
    render(
      <InfiniteListFooter
        hasNextPage
        isFetchingNextPage
        onLoadMore={() => {}}
        loadingLabel="Cargando más reclamos..."
        loadMoreLabel="Cargar más"
        endLabel="Fin."
      />
    );

    expect(screen.getByRole('status')).toHaveTextContent('Cargando más reclamos...');
  });

  it('shows end label when all items are loaded', () => {
    render(
      <InfiniteListFooter
        hasNextPage={false}
        isFetchingNextPage={false}
        onLoadMore={() => {}}
        loadingLabel="Cargando..."
        loadMoreLabel="Cargar más"
        endLabel="No hay más elementos."
      />
    );

    expect(screen.getByText('No hay más elementos.')).toBeInTheDocument();
  });
});
