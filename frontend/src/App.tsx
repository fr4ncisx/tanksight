import { lazy, Suspense, useState } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './auth/AuthContext';
import { ErrorBoundary } from './components/ErrorBoundary';
import { DemoBar } from './components/layout/DemoBar';
import { DocumentTitle } from './components/layout/DocumentTitle';
import { Footer } from './components/layout/Footer';
import { RouteStage } from './components/layout/RouteStage';
import { SkeletonRows } from './components/Loading';
import { Navbar } from './components/Navbar';
import { ScrollToTop } from './components/ScrollToTop';
import { messages } from './i18n/es-AR';
import { AdminPage } from './pages/AdminPage';
import { CitizenPage } from './pages/CitizenPage';
import { CrewPage } from './pages/CrewPage';
import { CutsAndAlertsPage } from './pages/CutsAndAlertsPage';
import { HelpPage } from './pages/HelpPage';
import { LegalSection } from './pages/LegalSection';
import { LoginPage } from './pages/LoginPage';
import { NotFoundPage } from './pages/NotFoundPage';
import { OperatorPage } from './pages/OperatorPage';
import { PublicPortalPage } from './pages/PublicPortalPage';
import { RecoveryPage } from './pages/RecoveryPage';
import { RegisterPage } from './pages/RegisterPage';

const FlowMetricsPage = lazy(async () => {
  const module = await import('./pages/FlowMetricsPage');
  return { default: module.FlowMetricsPage };
});

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 15_000,
      retry: 1
    }
  }
});

function readInitialTheme(): boolean {
  try {
    return globalThis.localStorage?.getItem('ts_theme') === 'dark';
  } catch {
    return false;
  }
}

export function AppContent() {
  const [darkMode, setDarkMode] = useState<boolean>(readInitialTheme);

  const toggleDarkMode = () => {
    setDarkMode((prev) => {
      const next = !prev;
      try {
        globalThis.localStorage?.setItem('ts_theme', next ? 'dark' : 'light');
      } catch {
        return next;
      }
      return next;
    });
  };

  return (
    <div className="app-root" data-theme={darkMode ? 'dark' : 'light'}>
      <a href="#main-content" className="skip-link">
        {messages.nav.skipToContent}
      </a>
      <DocumentTitle />
      <Navbar darkMode={darkMode} onToggleDarkMode={toggleDarkMode} showThemeToggle />
      <DemoBar />
      <ErrorBoundary>
        <RouteStage>
          <Suspense
            fallback={
              <main id="main-content" tabIndex={-1} className="page-shell">
                <SkeletonRows count={4} />
              </main>
            }
          >
            <Routes>
              <Route path="/" element={<PublicPortalPage />} />
              <Route path="/tanks" element={<PublicPortalPage />} />
              <Route path="/cuts" element={<CutsAndAlertsPage />} />
              <Route path="/flows" element={<Navigate to="/" replace />} />
              <Route path="/flow" element={<Navigate to="/" replace />} />
              <Route path="/access" element={<LoginPage />} />
              <Route path="/login" element={<Navigate to="/access" replace />} />
              <Route path="/accounts" element={<RegisterPage />} />
              <Route path="/register" element={<Navigate to="/accounts" replace />} />
              <Route path="/recovery" element={<RecoveryPage />} />
              <Route path="/citizen" element={<CitizenPage />} />
              <Route path="/operator" element={<OperatorPage />} />
              <Route path="/operator/flows" element={<FlowMetricsPage />} />
              <Route path="/crew" element={<CrewPage />} />
              <Route path="/admin" element={<AdminPage />} />
              <Route element={<LegalSection />}>
                <Route path="/privacy" element={null} />
                <Route path="/terms" element={null} />
                <Route path="/transparency" element={null} />
              </Route>
              <Route path="/help" element={<HelpPage />} />
              <Route path="*" element={<NotFoundPage />} />
            </Routes>
          </Suspense>
        </RouteStage>
      </ErrorBoundary>
      <Footer />
    </div>
  );
}

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <BrowserRouter>
          <ScrollToTop />
          <AppContent />
        </BrowserRouter>
      </AuthProvider>
    </QueryClientProvider>
  );
}
