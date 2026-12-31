import { useEffect, useMemo, useState, type FormEvent } from 'react';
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
import { CisternLegendIcon, WaterTowerLegendIcon } from '../components/CivicVector';
import { ErrorState } from '../components/ErrorState';
import { focusFirstInvalid } from '../components/FieldError';
import { OperatorAlertsCard } from '../components/operator/OperatorAlertsCard';
import { OperatorComplaintsSection } from '../components/operator/OperatorComplaintsSection';
import { OperatorScheduledCutsCard } from '../components/operator/OperatorScheduledCutsCard';
import { OperatorTanksTable } from '../components/operator/OperatorTanksTable';
import { StatusBadge } from '../components/StatusBadge';
import { ZoneMap } from '../components/ZoneMap';
import { messages } from '../i18n/es-AR';
import type { PagedResponse } from '../types/common';
import type { Complaint } from '../types/complaints';
import type { CrewMember } from '../types/identity';
import type { OperatorDashboard } from '../types/network';

const OPERATOR_COMPLAINTS_PAGE_SIZE = 10;

export function OperatorPage() {
  const { user, hasRole } = useAuth();
  const queryClient = useQueryClient();
  const [liveDashboard, setLiveDashboard] = useState<OperatorDashboard | null>(null);
  const [selectedTankId, setSelectedTankId] = useState<string | null>(null);
  const [crewUserId, setCrewUserId] = useState('');
  const [cutZoneId, setCutZoneId] = useState('');
  const [cutStartsAt, setCutStartsAt] = useState('');
  const [cutEndsAt, setCutEndsAt] = useState('');
  const [cutReason, setCutReason] = useState('');
  const [cutTouched, setCutTouched] = useState<Record<string, boolean>>({});
  const [feedback, setFeedback] = useState<{ kind: 'success' | 'error'; text: string } | null>(
    null
  );

  const cutErrors: Record<string, string | undefined> = {
    cutZoneId: !cutZoneId ? 'Seleccioná el sector afectado por el corte.' : undefined,
    cutStartsAt: !cutStartsAt ? 'Indicá la fecha y hora de inicio.' : undefined,
    cutEndsAt: !cutEndsAt
      ? 'Indicá la fecha y hora estimada de finalización.'
      : cutStartsAt && new Date(cutEndsAt) <= new Date(cutStartsAt)
        ? 'El cierre del corte debe ser posterior al inicio.'
        : undefined,
    cutReason:
      cutReason.trim().length === 0
        ? 'Describí el motivo del corte programado.'
        : cutReason.trim().length < 4
          ? 'Escribí al menos 4 caracteres para el motivo.'
          : undefined
  };

  const allowed = Boolean(user && (hasRole('OPERATOR') || hasRole('ADMIN')));

  const dashboardQuery = useQuery({
    queryKey: ['operator-dashboard'],
    enabled: allowed,
    queryFn: () => apiFetch<OperatorDashboard>('/api/v1/operator/dashboard')
  });

  const complaintsQuery = useInfiniteQuery({
    queryKey: ['operator-complaints'],
    enabled: allowed,
    initialPageParam: 0,
    queryFn: ({ pageParam }) =>
      apiFetch<PagedResponse<Complaint>>(
        `/api/v1/operator/complaints?page=${pageParam}&size=${OPERATOR_COMPLAINTS_PAGE_SIZE}`
      ),
    getNextPageParam: (lastPage) => {
      const loaded = (lastPage.page + 1) * lastPage.size;
      return loaded < lastPage.totalElements ? lastPage.page + 1 : undefined;
    }
  });

  const allComplaints = useMemo(
    () => complaintsQuery.data?.pages.flatMap((p) => p.items) ?? [],
    [complaintsQuery.data]
  );
  const totalComplaints = complaintsQuery.data?.pages[0]?.totalElements ?? 0;

  const crewsQuery = useQuery({
    queryKey: ['operator-crews'],
    enabled: allowed,
    queryFn: () => apiFetch<CrewMember[]>('/api/v1/operator/crews')
  });

  useEffect(() => {
    if (!allowed) return;
    const source = new EventSource('/api/v1/operator/stream');
    source.addEventListener('operator-dashboard', (event) => {
      try {
        setLiveDashboard(JSON.parse((event as MessageEvent<string>).data) as OperatorDashboard);
      } catch {
        return;
      }
    });
    return () => {
      source.close();
    };
  }, [allowed]);

  const showError = (err: unknown, fallback: string) => {
    setFeedback({
      kind: 'error',
      text: describeApiError(err, fallback)
    });
  };

  const ackMutation = useMutation({
    mutationFn: (id: string) =>
      apiFetch(`/api/v1/operator/alerts/${id}`, {
        method: 'PATCH',
        body: JSON.stringify({ action: 'ACKNOWLEDGE' })
      }),
    onSuccess: () => {
      setFeedback({ kind: 'success', text: 'Alerta reconocida.' });
      void queryClient.invalidateQueries({ queryKey: ['operator-dashboard'] });
    },
    onError: (err) => showError(err, 'No se pudo reconocer la alerta.')
  });

  const resolveMutation = useMutation({
    mutationFn: (id: string) =>
      apiFetch(`/api/v1/operator/alerts/${id}`, {
        method: 'PATCH',
        body: JSON.stringify({ action: 'RESOLVE' })
      }),
    onSuccess: () => {
      setFeedback({ kind: 'success', text: 'Alerta resuelta.' });
      void queryClient.invalidateQueries({ queryKey: ['operator-dashboard'] });
    },
    onError: (err) => showError(err, 'No se pudo resolver la alerta.')
  });

  const reviewMutation = useMutation({
    mutationFn: (id: string) =>
      apiFetch(`/api/v1/operator/complaints/${id}`, {
        method: 'PATCH',
        body: JSON.stringify({ action: 'REVIEW' })
      }),
    onSuccess: () => {
      setFeedback({ kind: 'success', text: 'Reclamo pasado a revisión.' });
      void queryClient.invalidateQueries({ queryKey: ['operator-complaints'] });
    },
    onError: (err) => showError(err, 'No se pudo actualizar el reclamo.')
  });

  const assignMutation = useMutation({
    mutationFn: ({ id, targetCrewId }: { id: string; targetCrewId: string }) =>
      apiFetch(`/api/v1/operator/complaints/${id}`, {
        method: 'PATCH',
        body: JSON.stringify({ action: 'ASSIGN', crewUserId: targetCrewId })
      }),
    onSuccess: () => {
      setFeedback({ kind: 'success', text: 'Reclamo asignado a cuadrilla.' });
      void queryClient.invalidateQueries({ queryKey: ['operator-complaints'] });
    },
    onError: (err) => showError(err, 'No se pudo asignar el reclamo.')
  });

  const closeMutation = useMutation({
    mutationFn: (id: string) =>
      apiFetch(`/api/v1/operator/complaints/${id}`, {
        method: 'PATCH',
        body: JSON.stringify({ action: 'CLOSE' })
      }),
    onSuccess: () => {
      setFeedback({ kind: 'success', text: 'Reclamo cerrado.' });
      void queryClient.invalidateQueries({ queryKey: ['operator-complaints'] });
    },
    onError: (err) => showError(err, 'No se pudo cerrar el reclamo.')
  });

  const cutMutation = useMutation({
    mutationFn: () =>
      apiFetch('/api/v1/operator/scheduled-cuts', {
        method: 'POST',
        body: JSON.stringify({
          zoneId: cutZoneId,
          startsAt: new Date(cutStartsAt).toISOString(),
          endsAt: new Date(cutEndsAt).toISOString(),
          reason: cutReason
        })
      }),
    onSuccess: () => {
      setCutReason('');
      setCutTouched({});
      setFeedback({ kind: 'success', text: 'Corte programado registrado.' });
      void queryClient.invalidateQueries({ queryKey: ['operator-dashboard'] });
    },
    onError: (err) => showError(err, 'No se pudo programar el corte.')
  });

  if (!allowed) {
    return (
      <ErrorState
        kind="restricted"
        code="403"
        title="Acceso restringido"
        description="Esta sección está reservada para cuentas de operación o administración."
        actionLabel="Iniciar sesión"
        actionTo="/access"
        secondaryLabel="Volver al estado de red"
        secondaryTo="/"
      />
    );
  }

  const dashboard = liveDashboard ?? dashboardQuery.data ?? null;
  const crewOptions = Array.isArray(crewsQuery.data) ? crewsQuery.data : [];

  const handleCutSubmit = (e: FormEvent) => {
    e.preventDefault();
    setCutTouched({ cutZoneId: true, cutStartsAt: true, cutEndsAt: true, cutReason: true });
    if (cutErrors.cutZoneId || cutErrors.cutStartsAt || cutErrors.cutEndsAt || cutErrors.cutReason) {
      focusFirstInvalid(cutErrors, [
        { key: 'cutZoneId', id: 'cut-zone' },
        { key: 'cutStartsAt', id: 'cut-start' },
        { key: 'cutEndsAt', id: 'cut-end' },
        { key: 'cutReason', id: 'cut-reason' }
      ]);
      return;
    }
    setFeedback(null);
    cutMutation.mutate();
  };

  return (
    <main id="main-content" tabIndex={-1} className="page-shell">
      <section className="status-strip">
        <div className="status-strip-title">
          <h1>{messages.operator.heading}</h1>
          <span className="updated-stamp mono">
            {dashboard
              ? new Date(dashboard.updatedAt).toLocaleTimeString('es-AR', { hour12: false })
              : '--:--:--'}
          </span>
        </div>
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

      <article className="card map-card">
        <div className="map-header">
          <h2>{messages.portal.mapTitle}</h2>
          <span className="muted">
            Pasá el cursor o hacé clic sobre un tanque para resaltar su cobertura
          </span>
        </div>
        <ZoneMap
          zones={dashboard?.zones ?? dashboard?.summary.zones ?? []}
          tanks={dashboard?.tanks ?? []}
          cuts={dashboard?.activeCuts ?? []}
          selectedTankId={selectedTankId}
          onSelectTank={setSelectedTankId}
        />
        <div className="legend-row">
          <span className="legend-line-item">
            <WaterTowerLegendIcon />
            <span>{messages.portal.legendTank}</span>
          </span>
          <span className="legend-line-item">
            <CisternLegendIcon />
            <span>{messages.portal.legendCistern}</span>
          </span>
          <StatusBadge status="NORMAL" />
          <StatusBadge status="AT_RISK" />
          <StatusBadge status="OUT_OF_SERVICE" />
          <StatusBadge status="SCHEDULED_CUT" />
          <span className="legend-line-item">
            <span className="legend-line-swatch" aria-hidden="true" />
            <span>{messages.portal.legendSector}</span>
          </span>
        </div>
      </article>

      <OperatorTanksTable
        tanks={dashboard?.tanks ?? []}
        isLoading={dashboardQuery.isLoading && !dashboard}
        selectedTankId={selectedTankId}
        onHoverTank={setSelectedTankId}
        onToggleTank={(id) => setSelectedTankId((prev) => (prev === id ? null : id))}
      />

      <section className="two-col-grid">
        <OperatorAlertsCard
          alerts={dashboard?.alerts ?? []}
          isLoading={dashboardQuery.isLoading && !dashboard}
          isAcknowledging={ackMutation.isPending}
          isResolving={resolveMutation.isPending}
          onAcknowledge={(id) => ackMutation.mutate(id)}
          onResolve={(id) => resolveMutation.mutate(id)}
        />

        <OperatorScheduledCutsCard
          zones={dashboard?.summary.zones ?? []}
          cutZoneId={cutZoneId}
          cutStartsAt={cutStartsAt}
          cutEndsAt={cutEndsAt}
          cutReason={cutReason}
          touched={cutTouched}
          errors={cutErrors}
          isSubmitting={cutMutation.isPending}
          onZoneChange={setCutZoneId}
          onStartsAtChange={setCutStartsAt}
          onEndsAtChange={setCutEndsAt}
          onReasonChange={setCutReason}
          onBlurField={(field) => setCutTouched((prev) => ({ ...prev, [field]: true }))}
          onSubmit={handleCutSubmit}
        />
      </section>

      <OperatorComplaintsSection
        complaints={allComplaints}
        totalComplaints={totalComplaints}
        crewOptions={crewOptions}
        crewUserId={crewUserId}
        crewsLoading={crewsQuery.isLoading}
        complaintsLoading={complaintsQuery.isLoading}
        complaintsError={complaintsQuery.isError}
        hasNextPage={Boolean(complaintsQuery.hasNextPage)}
        isFetchingNextPage={complaintsQuery.isFetchingNextPage}
        isReviewing={reviewMutation.isPending}
        isAssigning={assignMutation.isPending}
        isClosing={closeMutation.isPending}
        onCrewChange={setCrewUserId}
        onReview={(id) => reviewMutation.mutate(id)}
        onAssign={(id, targetCrewId) => assignMutation.mutate({ id, targetCrewId })}
        onClose={(id) => closeMutation.mutate(id)}
        onRetry={() => void complaintsQuery.refetch()}
        onLoadMore={() => void complaintsQuery.fetchNextPage()}
      />
    </main>
  );
}
