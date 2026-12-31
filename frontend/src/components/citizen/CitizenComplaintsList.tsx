import { messages } from '../../i18n/es-AR';
import type { Complaint, ComplaintStatus } from '../../types/complaints';
import { formatDate } from '../../utils/formatters';
import { EmptyStateVector } from '../CivicVector';
import { ErrorState } from '../ErrorState';
import { InfiniteListFooter } from '../InfiniteListFooter';
import { SkeletonRows } from '../Loading';

const COMPLAINT_DOT: Record<ComplaintStatus, string> = {
  NEW: 'status-at-risk',
  IN_REVIEW: 'status-cut',
  ASSIGNED: 'status-cut',
  IN_PROGRESS: 'status-at-risk',
  RESOLVED: 'status-normal',
  CLOSED: 'status-normal'
};

interface CitizenComplaintsListProps {
  complaints: Complaint[];
  totalComplaints: number;
  isLoading: boolean;
  isError: boolean;
  hasNextPage: boolean;
  isFetchingNextPage: boolean;
  onRetry: () => void;
  onLoadMore: () => void;
}

export function CitizenComplaintsList({
  complaints,
  totalComplaints,
  isLoading,
  isError,
  hasNextPage,
  isFetchingNextPage,
  onRetry,
  onLoadMore
}: CitizenComplaintsListProps) {
  return (
    <article className="card">
      <div className="complaints-card-head">
        <h2>{messages.citizen.myComplaints}</h2>
        {!isLoading && totalComplaints > 0 && (
          <span className="muted mono">
            Mostrando {complaints.length} de {totalComplaints}
          </span>
        )}
      </div>

      {isLoading ? (
        <SkeletonRows count={5} />
      ) : isError ? (
        <ErrorState
          kind="error"
          compact
          title="No pudimos cargar tus reclamos"
          description="Revisá tu conexión e intentá nuevamente."
          onRetry={onRetry}
        />
      ) : complaints.length > 0 ? (
        <>
          <div className="stack-list">
            {complaints.map((c) => (
              <div className="item-row" key={c.id}>
                <div>
                  <strong>{c.categoryName}</strong>
                  <span className="muted">{c.description}</span>
                  <span className="muted mono">
                    {c.addressSnapshot}
                    {c.createdAt ? ` · ${formatDate(c.createdAt)}` : ''}
                  </span>
                </div>
                <span className="status-indicator">
                  <span className={`status-dot ${COMPLAINT_DOT[c.status]}`} aria-hidden="true" />
                  <span>{messages.complaintStatus[c.status]}</span>
                </span>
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
    </article>
  );
}
