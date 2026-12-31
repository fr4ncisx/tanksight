import { Component, type ErrorInfo, type ReactNode } from 'react';
import { ErrorState } from './ErrorState';

interface ErrorBoundaryProps {
  children: ReactNode;
}

interface ErrorBoundaryState {
  hasError: boolean;
}

export class ErrorBoundary extends Component<ErrorBoundaryProps, ErrorBoundaryState> {
  state: ErrorBoundaryState = { hasError: false };

  static getDerivedStateFromError(): ErrorBoundaryState {
    return { hasError: true };
  }

  componentDidCatch(_error: Error, _info: ErrorInfo) {
    void _error;
    void _info;
  }

  private handleReload = () => {
    window.location.reload();
  };

  render() {
    if (this.state.hasError) {
      return (
        <ErrorState
          kind="error"
          title="Ocurrió un problema inesperado"
          description="No pudimos mostrar esta sección en este momento. Recargá la página para volver a intentarlo."
          onRetry={this.handleReload}
          retryLabel="Recargar página"
          secondaryLabel="Volver al estado de red"
          secondaryTo="/"
        />
      );
    }

    return this.props.children;
  }
}
