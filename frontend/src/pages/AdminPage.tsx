import { useMemo, useState, type FormEvent } from 'react';
import {
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient
} from '@tanstack/react-query';
import { AlertCircle, CheckCircle2 } from 'lucide-react';
import { apiFetch } from '../api/client';
import { describeApiError } from '../api/errors';
import { useAuth } from '../auth/AuthContext';
import { AlertRulesTable } from '../components/admin/AlertRulesTable';
import { SimulatorPanel } from '../components/admin/SimulatorPanel';
import { UsersTable } from '../components/admin/UsersTable';
import { ErrorState } from '../components/ErrorState';
import { messages } from '../i18n/es-AR';
import type { AlertRule } from '../types/alerting';
import type { PagedResponse } from '../types/common';
import type { UserSummary } from '../types/identity';
import type { PublicOverview } from '../types/network';
import type { SimulatorState } from '../types/telemetry';

const ADMIN_PAGE_SIZE = 10;

export function AdminPage() {
  const { user, hasRole } = useAuth();
  const queryClient = useQueryClient();
  const allowed = Boolean(user && hasRole('ADMIN'));
  const [scenario, setScenario] = useState('NORMAL');
  const [targetTankCode, setTargetTankCode] = useState('');
  const [feedback, setFeedback] = useState<{ kind: 'success' | 'error'; text: string } | null>(
    null
  );

  const simQuery = useQuery({
    queryKey: ['sim-state'],
    enabled: allowed,
    queryFn: () => apiFetch<SimulatorState>('/api/v1/admin/simulator/scenarios')
  });

  const overviewQuery = useQuery({
    queryKey: ['admin-tanks-overview'],
    enabled: allowed,
    queryFn: () => apiFetch<PublicOverview>('/api/v1/public/overview')
  });

  const rulesQuery = useInfiniteQuery({
    queryKey: ['admin-rules'],
    enabled: allowed,
    initialPageParam: 0,
    queryFn: ({ pageParam }) =>
      apiFetch<PagedResponse<AlertRule>>(
        `/api/v1/admin/alert-rules?page=${pageParam}&size=${ADMIN_PAGE_SIZE}`
      ),
    getNextPageParam: (lastPage) => {
      const loaded = (lastPage.page + 1) * lastPage.size;
      return loaded < lastPage.totalElements ? lastPage.page + 1 : undefined;
    }
  });

  const usersQuery = useInfiniteQuery({
    queryKey: ['admin-users'],
    enabled: allowed,
    initialPageParam: 0,
    queryFn: ({ pageParam }) =>
      apiFetch<PagedResponse<UserSummary>>(
        `/api/v1/admin/users?page=${pageParam}&size=${ADMIN_PAGE_SIZE}`
      ),
    getNextPageParam: (lastPage) => {
      const loaded = (lastPage.page + 1) * lastPage.size;
      return loaded < lastPage.totalElements ? lastPage.page + 1 : undefined;
    }
  });

  const allRules = useMemo(
    () => rulesQuery.data?.pages.flatMap((p) => p.items) ?? [],
    [rulesQuery.data]
  );
  const totalRules = rulesQuery.data?.pages[0]?.totalElements ?? 0;

  const allUsers = useMemo(
    () => usersQuery.data?.pages.flatMap((p) => p.items) ?? [],
    [usersQuery.data]
  );
  const totalUsers = usersQuery.data?.pages[0]?.totalElements ?? 0;

  const setScenarioMutation = useMutation({
    mutationFn: () =>
      apiFetch('/api/v1/admin/simulator/scenarios', {
        method: 'POST',
        body: JSON.stringify({
          scenario,
          targetTankCode: targetTankCode.trim() ? targetTankCode.trim() : null
        })
      }),
    onSuccess: () => {
      setFeedback({ kind: 'success', text: 'Escenario aplicado.' });
      void queryClient.invalidateQueries({ queryKey: ['sim-state'] });
    },
    onError: (err) =>
      setFeedback({
        kind: 'error',
        text: describeApiError(err, 'No se pudo aplicar el escenario.')
      })
  });

  const tickMutation = useMutation({
    mutationFn: () => apiFetch('/api/v1/admin/simulator/tick', { method: 'POST' }),
    onSuccess: () => {
      setFeedback({ kind: 'success', text: 'Lectura ejecutada.' });
      void queryClient.invalidateQueries({ queryKey: ['sim-state'] });
    },
    onError: (err) =>
      setFeedback({
        kind: 'error',
        text: describeApiError(err, 'No se pudo ejecutar la lectura.')
      })
  });

  if (!allowed) {
    return (
      <ErrorState
        kind="restricted"
        code="403"
        title="Acceso restringido"
        description="Esta sección está reservada para cuentas de administración."
        actionLabel="Iniciar sesión"
        actionTo="/access"
        secondaryLabel="Volver al estado de red"
        secondaryTo="/"
      />
    );
  }

  const handleScenarioSubmit = (e: FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    setScenarioMutation.mutate();
  };

  return (
    <main id="main-content" tabIndex={-1} className="page-shell">
      <section className="status-strip">
        <h1>{messages.admin.heading}</h1>
      </section>

      {feedback && (
        <div
          className={`banner ${feedback.kind === 'error' ? 'banner-error' : 'banner-success'}`}
          role={feedback.kind === 'error' ? 'alert' : 'status'}
        >
          {feedback.kind === 'error' ? (
            <AlertCircle size={16} aria-hidden="true" />
          ) : (
            <CheckCircle2 size={16} aria-hidden="true" />
          )}
          <span>{feedback.text}</span>
        </div>
      )}

      <section className="two-col-grid">
        <SimulatorPanel
          simLoading={simQuery.isLoading}
          simState={simQuery.data}
          scenario={scenario}
          targetTankCode={targetTankCode}
          tankOptions={overviewQuery.data?.tanks ?? []}
          isApplying={setScenarioMutation.isPending}
          isTicking={tickMutation.isPending}
          onScenarioChange={setScenario}
          onTargetTankChange={setTargetTankCode}
          onSubmit={handleScenarioSubmit}
          onRunTick={() => tickMutation.mutate()}
        />

        <AlertRulesTable
          rules={allRules}
          totalRules={totalRules}
          pageSize={ADMIN_PAGE_SIZE}
          isLoading={rulesQuery.isLoading}
          isError={rulesQuery.isError}
          hasNextPage={Boolean(rulesQuery.hasNextPage)}
          isFetchingNextPage={rulesQuery.isFetchingNextPage}
          onRetry={() => void rulesQuery.refetch()}
          onLoadMore={() => void rulesQuery.fetchNextPage()}
        />
      </section>

      <UsersTable
        users={allUsers}
        totalUsers={totalUsers}
        pageSize={ADMIN_PAGE_SIZE}
        isLoading={usersQuery.isLoading}
        isError={usersQuery.isError}
        hasNextPage={Boolean(usersQuery.hasNextPage)}
        isFetchingNextPage={usersQuery.isFetchingNextPage}
        onRetry={() => void usersQuery.refetch()}
        onLoadMore={() => void usersQuery.fetchNextPage()}
      />
    </main>
  );
}
