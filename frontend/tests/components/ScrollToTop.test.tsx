import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { Link, MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, describe, expect, it, mock } from 'bun:test';
import { ScrollToTop } from '../../src/components/ScrollToTop';

afterEach(() => {
  cleanup();
  mock.restore();
});

function setup(initialEntry: string) {
  const scrollToMock = mock();
  const scrollIntoViewMock = mock();
  window.scrollTo = scrollToMock as unknown as typeof window.scrollTo;
  Element.prototype.scrollIntoView = scrollIntoViewMock;

  render(
    <MemoryRouter initialEntries={[initialEntry]}>
      <ScrollToTop />
      <nav>
        <Link to="/cuts">Cortes</Link>
        <Link to="/?zone=z1">Ver zona</Link>
        <Link to="/cuts#alertas">Alertas</Link>
      </nav>
      <Routes>
        <Route
          path="/"
          element={
            <section id="mapa">
              <h1>Inicio</h1>
            </section>
          }
        />
        <Route
          path="/cuts"
          element={
            <section id="alertas">
              <h1>Cortes</h1>
            </section>
          }
        />
      </Routes>
    </MemoryRouter>
  );

  return { scrollToMock, scrollIntoViewMock };
}

describe('ScrollToTop', () => {
  it('scrolls smoothly to top on route change and respects reduced motion', () => {
    window.matchMedia = (() => ({ matches: false })) as unknown as typeof window.matchMedia;
    const { scrollToMock } = setup('/');
    expect(scrollToMock).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('link', { name: 'Cortes' }));
    expect(scrollToMock).toHaveBeenCalledWith({ top: 0, left: 0, behavior: 'smooth' });

    cleanup();
    window.matchMedia = (() => ({ matches: true })) as unknown as typeof window.matchMedia;
    const reduced = setup('/');
    fireEvent.click(screen.getByRole('link', { name: 'Cortes' }));
    expect(reduced.scrollToMock).toHaveBeenCalledWith({ top: 0, left: 0, behavior: 'auto' });
  });

  it('scrolls to #mapa when navigating with ?zone= and respects hash anchors', () => {
    window.matchMedia = (() => ({ matches: true })) as unknown as typeof window.matchMedia;
    const { scrollToMock, scrollIntoViewMock } = setup('/cuts');

    fireEvent.click(screen.getByRole('link', { name: 'Ver zona' }));
    expect(scrollIntoViewMock).toHaveBeenCalledWith({ behavior: 'auto' });
    expect(scrollToMock).not.toHaveBeenCalled();

    scrollIntoViewMock.mockClear();
    fireEvent.click(screen.getByRole('link', { name: 'Alertas' }));
    expect(scrollIntoViewMock).toHaveBeenCalledWith({ behavior: 'auto' });
  });
});
