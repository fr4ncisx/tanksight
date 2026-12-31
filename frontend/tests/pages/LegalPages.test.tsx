import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it } from 'bun:test';
import {
  LegalSection,
  PrivacyPage,
  TermsPage,
  TransparencyPage
} from '../../src/pages/LegalSection';

describe('LegalPages', () => {
  it('renders plain-language non-official privacy, terms, and transparency routes', () => {
    const { unmount } = render(
      <MemoryRouter initialEntries={['/privacy']}>
        <Routes>
          <Route path="/privacy" element={<PrivacyPage />} />
        </Routes>
      </MemoryRouter>
    );
    expect(screen.getByRole('heading', { name: 'Política de privacidad' })).toBeTruthy();
    expect(screen.getByText(/no oficial/i)).toBeTruthy();
    expect(document.body.textContent).not.toMatch(/HttpOnly|SameSite|CSRF|JWT|PII|cookies técnicas/i);
    unmount();

    const termsRender = render(
      <MemoryRouter initialEntries={['/terms']}>
        <Routes>
          <Route path="/terms" element={<TermsPage />} />
        </Routes>
      </MemoryRouter>
    );
    expect(screen.getByRole('heading', { name: 'Condiciones de uso' })).toBeTruthy();
    expect(document.body.textContent).not.toMatch(/endpoints/i);
    termsRender.unmount();

    render(
      <MemoryRouter initialEntries={['/transparency']}>
        <Routes>
          <Route path="/transparency" element={<TransparencyPage />} />
        </Routes>
      </MemoryRouter>
    );
    expect(screen.getByRole('heading', { name: 'Transparencia y alcance de datos' })).toBeTruthy();
    expect(document.body.textContent).not.toMatch(/GET \/api\//i);
    expect(screen.getByText('Consultas públicas disponibles')).toBeTruthy();
  });

  it('keeps the legal tab bar mounted and slides only the body horizontally between tabs', () => {
    const { container } = render(
      <MemoryRouter initialEntries={['/privacy']}>
        <Routes>
          <Route element={<LegalSection />}>
            <Route path="/privacy" element={null} />
            <Route path="/terms" element={null} />
            <Route path="/transparency" element={null} />
          </Route>
        </Routes>
      </MemoryRouter>
    );

    const tabsBefore = container.querySelector('.legal-tabs');
    expect(container.querySelector('.legal-body')?.className).toBe('legal-body');

    fireEvent.click(screen.getByRole('link', { name: 'Transparencia' }));
    expect(container.querySelector('.legal-tabs')).toBe(tabsBefore);
    expect(container.querySelector('.legal-body')?.className).toContain('is-forward');

    fireEvent.click(screen.getByRole('link', { name: 'Condiciones' }));
    expect(container.querySelector('.legal-tabs')).toBe(tabsBefore);
    expect(container.querySelector('.legal-body')?.className).toContain('is-backward');
  });
});
