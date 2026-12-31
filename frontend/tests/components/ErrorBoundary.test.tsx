import { render, screen } from '@testing-library/react';
import { describe, expect, it, spyOn } from 'bun:test';
import { MemoryRouter } from 'react-router-dom';
import { ErrorBoundary } from '../../src/components/ErrorBoundary';

function ExplodingChild(): React.ReactElement {
  throw new Error('render failure');
}

describe('ErrorBoundary', () => {
  it('catches render errors and displays the fallback recovery state', () => {
    const consoleSpy = spyOn(console, 'error').mockImplementation(() => {});
    try {
      render(
        <MemoryRouter>
          <ErrorBoundary>
            <ExplodingChild />
          </ErrorBoundary>
        </MemoryRouter>
      );
      expect(screen.getByRole('alert')).toBeInTheDocument();
    } finally {
      consoleSpy.mockRestore();
    }
  });
});
