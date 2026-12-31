import { useMemo, useState } from 'react';
import { useInfiniteQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { AlertCircle, CheckCircle2 } from 'lucide-react';
import { apiFetch } from '../api/client';
import { describeApiError } from '../api/errors';
import { useAuth } from '../auth/AuthContext';
import { EmptyStateVector } from '../components/CivicVector';
import { ErrorState } from '../components/ErrorState';
import { InfiniteListFooter } from '../components/InfiniteListFooter';
import { SkeletonRows, Spinner } from '../components/Loading';
import { messages } from '../i18n/es-AR';
import type { PagedResponse } from '../types/common';
import type { CrewAssignment } from '../types/complaints';

const ASSIGNMENTS_PAGE_SIZE = 10;

export function CrewPage() {
  const { user, hasRole } = useAuth();
  const queryClient = useQueryClient();
  const [notesById, setNotesById] = useState<Record<string, string>>({});
  const [feedback, setFeedback] = useState<{ kind: 'success' | 'error'; text: string } | null>(
    null
  );
  const allowed = Boolean(user && (hasRole('CREW') || hasRole('ADMIN')));

  const assignmentsQuery = useInfiniteQuery({
    queryKey: ['crew-assignments'],
    enabled: allowed,
    initialPageParam: 0,
    queryFn: ({ pageParam }) =>
      apiFetch<PagedResponse<CrewAssignment>>(
        `/api/v1/crew/assignments?page=${pageParam}&size=${ASSIGNMENTS_PAGE_SIZE}`
      ),
    getNextPageParam: (lastPage) => {
      const loaded = (lastPage.page + 1) * lastPage.size;
      return loaded < lastPage.totalElements ? lastPage.page + 1 : undefined;
    }
  });

  const allAssignments = useMemo(
    () => assignmentsQuery.data?.pages.flatMap((p) => p.items) ?? [],
    [assignmentsQuery.data]
  );
  const totalAssignments = assignmentsQuery.data?.pages[0]?.totalElements ?? 0;

  const startMutation = useMutation({
    mutationFn: (id: string) =>
      apiFetch(`/api/v1/crew/assignments/${id}`, {
        method: 'PATCH',
        body: JSON.stringify({ action: 'START' })
      }),
    onSuccess: () => {
      setFeedback({ kind: 'success', text: 'Trabajo iniciado.' });
      void queryClient.invalidateQueries({ queryKey: ['crew-assignments'] });
    },
    onError: (err) =>
      setFeedback({
        kind: 'error',
        text: describeApiError(err, 'No se pudo iniciar el trabajo.')
      })
  });

  const resolveMutation = useMutation({
    mutationFn: ({ id, notes }: { id: string; notes: string }) => {
      const cleaned = notes.trim();
      return apiFetch(`/api/v1/crew/assignments/${id}`, {
        method: 'PATCH',
        body: JSON.stringify({
          action: 'RESOLVE',
          resolutionNotes: cleaned.length > 0 ? cleaned : 'Intervención completada en sitio'
        })
      });
    },
    onSuccess: (_, variables) => {
      setNotesById((prev) => {
        const next = { ...prev };
        delete next[variables.id];
        return next;
      });
      setFeedback({ kind: 'success', text: 'Asignación marcada como resuelta.' });
      void queryClient.invalidateQueries({ queryKey: ['crew-assignments'] });
    },
    onError: (err) =>
      setFeedback({
        kind: 'error',
        text: describeApiError(err, 'No se pudo resolver la asignación.')
      })
  });

  if (!allowed) {
    return (
      <ErrorState
        kind="restricted"
        code="403"
        title="Acceso restringido"
        description="Esta sección está reservada para cuentas de cuadrilla o administración."
        actionLabel="Iniciar sesión"
        actionTo="/access"
        secondaryLabel="Volver al estado de red"
        secondaryTo="/"
      />
    );
  }

  return (
    <main id="main-content" tabIndex={-1} className="page-shell">
      <section className="status-strip">
        <div className="status-strip-title">
          <h1>{messages.crew.heading}</h1>
          <span className="muted">{user?.fullName}</span>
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

      <section className="card">
        <div className="complaints-card-head">
          <h2>Órdenes asignadas</h2>
          {!assignmentsQuery.isLoading && totalAssignments > 0 && (
            <span className="muted mono">
              Mostrando {allAssignments.length} de {totalAssignments}
            </span>
          )}
        </div>
        {assignmentsQuery.isLoading ? (
          <SkeletonRows count={3} />
        ) : assignmentsQuery.isError ? (
          <ErrorState
            kind="error"
            compact
            title="No pudimos cargar las asignaciones"
            description="Revisá tu conexión e intentá nuevamente."
            onRetry={() => void assignmentsQuery.refetch()}
          />
        ) : allAssignments.length > 0 ? (
          <>
            <div className="stack-list">
              {allAssignments.map((a) => (
                <div className="item-row crew-assignment-row" key={a.id}>
                  <div className="crew-assignment-body">
                    <strong>
                      {a.categoryName
                        ? `${a.categoryName}${a.zoneCode ? ` · ${a.zoneCode}` : ''}`
                        : `Orden ${a.complaintId.slice(0, 8)}`}
                    </strong>
                    {a.addressSnapshot && <span className="muted">{a.addressSnapshot}</span>}
                    {a.complaintDescription && (
                      <span className="muted">{a.complaintDescription}</span>
                    )}
                    {a.status === 'RESOLVED' && a.resolutionNotes && (
                      <span className="muted">Cierre: {a.resolutionNotes}</span>
                    )}
                    <span className="status-indicator">
                      <span
                        className={`status-dot ${a.status === 'RESOLVED' ? 'status-normal' : a.status === 'IN_PROGRESS' ? 'status-at-risk' : 'status-cut'}`}
                        aria-hidden="true"
                      />
                      <span>{messages.complaintStatus[a.status]}</span>
                    </span>
                    {a.status !== 'RESOLVED' && (
                      <div className="field crew-notes-field">
                        <label htmlFor={`crew-note-${a.id}`}>{messages.crew.notesLabel}</label>
                        <input
                          id={`crew-note-${a.id}`}
                          className="input"
                          maxLength={500}
                          placeholder={messages.crew.notesPlaceholder}
                          value={notesById[a.id] ?? ''}
                          onChange={(e) =>
                            setNotesById((prev) => ({ ...prev, [a.id]: e.target.value }))
                          }
                        />
                      </div>
                    )}
                  </div>
                  <div className="row-actions">
                    {a.status === 'ASSIGNED' && (
                      <button
                        type="button"
                        className="btn btn-secondary btn-sm"
                        disabled={startMutation.isPending}
                        onClick={() => startMutation.mutate(a.id)}
                      >
                        {startMutation.isPending && <Spinner />}
                        <span>{messages.crew.startWork}</span>
                      </button>
                    )}
                    {a.status !== 'RESOLVED' && (
                      <button
                        type="button"
                        className="btn btn-primary btn-sm"
                        disabled={resolveMutation.isPending}
                        onClick={() =>
                          resolveMutation.mutate({ id: a.id, notes: notesById[a.id] ?? '' })
                        }
                      >
                        {resolveMutation.isPending && <Spinner />}
                        <span>{messages.crew.markResolved}</span>
                      </button>
                    )}
                  </div>
                </div>
              ))}
            </div>
            <InfiniteListFooter
              hasNextPage={assignmentsQuery.hasNextPage}
              isFetchingNextPage={assignmentsQuery.isFetchingNextPage}
              onLoadMore={() => void assignmentsQuery.fetchNextPage()}
              loadingLabel="Cargando más asignaciones..."
              loadMoreLabel="Cargar más asignaciones"
              endLabel="No hay más asignaciones para mostrar."
            />
          </>
        ) : (
          <div className="empty-state">
            <EmptyStateVector kind="crew" />
            <span>{messages.crew.empty}</span>
          </div>
        )}
      </section>
    </main>
  );
}
