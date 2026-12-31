import { messages } from '../../i18n/es-AR';
import type { Complaint } from '../../types/complaints';
import type { CrewMember } from '../../types/identity';
import { EmptyStateVector } from '../CivicVector';
import { ErrorState } from '../ErrorState';
import { InfiniteListFooter } from '../InfiniteListFooter';
import { SkeletonRows } from '../Loading';

interface OperatorComplaintsSectionProps {
  complaints: Complaint[];
  totalComplaints: number;
  crewOptions: CrewMember[];
  crewUserId: string;
  crewsLoading: boolean;
  complaintsLoading: boolean;
  complaintsError: boolean;
  hasNextPage: boolean;
  isFetchingNextPage: boolean;
  isReviewing: boolean;
  isAssigning: boolean;
  isClosing: boolean;
  onCrewChange: (id: string) => void;
  onReview: (id: string) => void;
  onAssign: (id: string, crewUserId: string) => void;
  onClose: (id: string) => void;
  onRetry: () => void;
  onLoadMore: () => void;
}

export function OperatorComplaintsSection({
  complaints,
  totalComplaints,
  crewOptions,
  crewUserId,
  crewsLoading,
  complaintsLoading,
  complaintsError,
  hasNextPage,
  isFetchingNextPage,
  isReviewing,
  isAssigning,
  isClosing,
  onCrewChange,
  onReview,
  onAssign,
  onClose,
  onRetry,
  onLoadMore
}: OperatorComplaintsSectionProps) {
  return (
    <section className="card">
      <div className="complaints-card-head">
        <h2>{messages.operator.complaintsTitle}</h2>
        {!complaintsLoading && totalComplaints > 0 && (
          <span className="muted mono">
            Mostrando {complaints.length} de {totalComplaints}
          </span>
        )}
      </div>
      <div className="field" style={{ maxWidth: 340 }}>
        <label htmlFor="assign-crew-id">Cuadrilla para asignación</label>
        <select
          id="assign-crew-id"
          className="select"
          value={crewUserId}
          disabled={crewsLoading || crewOptions.length === 0}
          onChange={(e) => onCrewChange(e.target.value)}
        >
          <option value="">
            {crewsLoading
              ? 'Cargando cuadrillas...'
              : crewOptions.length === 0
                ? 'Sin cuadrillas activas'
                : 'Seleccionar cuadrilla...'}
          </option>
          {crewOptions.map((c) => (
            <option key={c.id} value={c.id}>
              {c.fullName}
            </option>
          ))}
        </select>
      </div>
      {complaintsLoading ? (
        <SkeletonRows count={4} />
      ) : complaintsError ? (
        <ErrorState
          kind="error"
          compact
          title="No pudimos cargar la bandeja de reclamos"
          description="Verificá tu conexión e intentá nuevamente."
          onRetry={onRetry}
        />
      ) : complaints.length > 0 ? (
        <>
          <div className="stack-list">
            {complaints.map((c) => (
              <div className="item-row" key={c.id}>
                <div>
                  <strong>
                    {c.categoryName} · {c.zoneCode} ({messages.complaintStatus[c.status]})
                  </strong>
                  <span className="muted">
                    {c.addressSnapshot} — {c.description}
                  </span>
                </div>
                <div className="row-actions">
                  {c.status === 'NEW' && (
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      disabled={isReviewing}
                      onClick={() => onReview(c.id)}
                    >
                      {messages.operator.reviewComplaint}
                    </button>
                  )}
                  {(c.status === 'NEW' || c.status === 'IN_REVIEW') && crewUserId && (
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      disabled={isAssigning}
                      onClick={() => onAssign(c.id, crewUserId)}
                    >
                      {messages.operator.assignCrew}
                    </button>
                  )}
                  {c.status === 'RESOLVED' && (
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      disabled={isClosing}
                      onClick={() => onClose(c.id)}
                    >
                      {messages.operator.closeComplaint}
                    </button>
                  )}
                </div>
              </div>
            ))}
          </div>
          <InfiniteListFooter
            hasNextPage={hasNextPage}
            isFetchingNextPage={isFetchingNextPage}
            onLoadMore={onLoadMore}
            loadingLabel="Cargando más reclamos..."
            loadMoreLabel="Cargar más reclamos"
            endLabel="No hay más reclamos para mostrar."
          />
        </>
      ) : (
        <div className="empty-state">
          <EmptyStateVector kind="complaints" />
          <span>{messages.citizen.emptyComplaints}</span>
        </div>
      )}
    </section>
  );
}
