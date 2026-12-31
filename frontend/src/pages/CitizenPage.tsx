import { useEffect, useMemo, useState, type FormEvent } from 'react';
import {
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient
} from '@tanstack/react-query';
import { AlertCircle, AlertTriangle, CheckCircle2, MapPin } from 'lucide-react';
import { Navigate, useSearchParams } from 'react-router-dom';
import { apiFetch } from '../api/client';
import { describeApiError } from '../api/errors';
import { useAuth } from '../auth/AuthContext';
import { CitizenComplaintsList } from '../components/citizen/CitizenComplaintsList';
import { CitizenDashboardSkeleton } from '../components/citizen/CitizenDashboardSkeleton';
import { CitizenServiceSummary } from '../components/citizen/CitizenServiceSummary';
import { NewComplaintForm } from '../components/citizen/NewComplaintForm';
import { focusFirstInvalid } from '../components/FieldError';
import { messages } from '../i18n/es-AR';
import type { PagedResponse } from '../types/common';
import type { Complaint, ComplaintCategory } from '../types/complaints';
import type { PublicOverview } from '../types/network';
import { buildZoneNotices, friendlyRoleLabel } from '../utils/notices';

const COMPLAINTS_PAGE_SIZE = 6;

export function CitizenPage() {
  const { user, loading: authLoading, hasRole } = useAuth();
  const queryClient = useQueryClient();
  const [searchParams] = useSearchParams();
  const [liveOverview, setLiveOverview] = useState<PublicOverview | null>(null);

  const [categoryId, setCategoryId] = useState('');
  const [description, setDescription] = useState('');
  const [complaintTouched, setComplaintTouched] = useState<Record<string, boolean>>({});
  const [feedback, setFeedback] = useState<{ kind: 'success' | 'error'; text: string } | null>(
    null
  );

  const complaintErrors: Record<string, string | undefined> = {
    categoryId: !categoryId ? 'Elegí el tipo de problema para poder derivar tu reclamo.' : undefined,
    description:
      description.trim().length === 0
        ? 'Contanos brevemente qué está pasando con tu servicio.'
        : description.trim().length < 5
          ? 'Escribí al menos 5 caracteres para describir el problema.'
          : description.trim().length > 1000
            ? 'La descripción no puede superar los 1000 caracteres.'
            : undefined
  };

  const isAccountHolder = Boolean(user && hasRole('CITIZEN'));

  const categoriesQuery = useQuery({
    queryKey: ['public-categories'],
    enabled: isAccountHolder,
    queryFn: () => apiFetch<ComplaintCategory[]>('/api/v1/public/complaint-categories')
  });

  const overviewQuery = useQuery({
    queryKey: ['public-overview'],
    enabled: isAccountHolder,
    staleTime: 30_000,
    queryFn: () => apiFetch<PublicOverview>('/api/v1/public/overview')
  });

  useEffect(() => {
    if (!isAccountHolder) return;
    const source = new EventSource('/api/v1/public/stream');
    source.addEventListener('public-summary', (event) => {
      try {
        setLiveOverview(JSON.parse((event as MessageEvent<string>).data) as PublicOverview);
      } catch {
        return;
      }
    });
    return () => {
      source.close();
    };
  }, [isAccountHolder]);

  const complaintsQuery = useInfiniteQuery({
    queryKey: ['citizen-complaints'],
    enabled: isAccountHolder,
    initialPageParam: 0,
    queryFn: ({ pageParam }) =>
      apiFetch<PagedResponse<Complaint>>(
        `/api/v1/citizen/complaints?page=${pageParam}&size=${COMPLAINTS_PAGE_SIZE}`
      ),
    getNextPageParam: (lastPage) => {
      const loaded = (lastPage.page + 1) * lastPage.size;
      return loaded < lastPage.totalElements ? lastPage.page + 1 : undefined;
    }
  });

  const { hasNextPage, isFetchingNextPage, fetchNextPage } = complaintsQuery;

  const allComplaints = useMemo(
    () => complaintsQuery.data?.pages.flatMap((p) => p.items) ?? [],
    [complaintsQuery.data]
  );
  const totalComplaints = complaintsQuery.data?.pages[0]?.totalElements ?? 0;

  const overview = liveOverview ?? overviewQuery.data ?? null;
  const homeZoneCode = user?.zoneCode ?? allComplaints[0]?.zoneCode ?? null;
  const homeAddress = user?.address ?? allComplaints[0]?.addressSnapshot ?? null;
  const homeZone = useMemo(
    () => overview?.zones.find((z) => z.code === homeZoneCode) ?? null,
    [overview, homeZoneCode]
  );
  const zoneNotices = useMemo(
    () => buildZoneNotices(overview, homeZoneCode),
    [overview, homeZoneCode]
  );
  const zoneCutsCount = zoneNotices.filter((n) => n.kind === 'cut').length;

  const createComplaintMutation = useMutation({
    mutationFn: () =>
      apiFetch<Complaint>('/api/v1/citizen/complaints', {
        method: 'POST',
        body: JSON.stringify({ categoryId, description: description.trim() })
      }),
    onSuccess: () => {
      setDescription('');
      setComplaintTouched({});
      setFeedback({ kind: 'success', text: messages.citizen.complaintCreated });
      void queryClient.invalidateQueries({ queryKey: ['citizen-complaints'] });
    },
    onError: (err) => {
      setFeedback({
        kind: 'error',
        text: describeApiError(err, 'No se pudo registrar el reclamo.')
      });
    }
  });

  const handleComplaintSubmit = (e: FormEvent) => {
    e.preventDefault();
    setComplaintTouched({ categoryId: true, description: true });
    if (complaintErrors.categoryId || complaintErrors.description) {
      focusFirstInvalid(complaintErrors, [
        { key: 'categoryId', id: 'complaint-category' },
        { key: 'description', id: 'complaint-desc' }
      ]);
      return;
    }
    setFeedback(null);
    createComplaintMutation.mutate();
  };

  if (authLoading) {
    return <CitizenDashboardSkeleton />;
  }

  if (!user) {
    const target = searchParams.get('tab') === 'register' ? '/accounts' : '/access';
    return (
      <Navigate
        to={target}
        replace
        state={
          target === '/access' ? { notice: messages.auth.guestComplaintNotice } : undefined
        }
      />
    );
  }

  const profileLabel = user.roles[0] ? friendlyRoleLabel(user.roles[0]) : '';

  return (
    <main id="main-content" tabIndex={-1} className="page-shell">
      <section className="status-strip">
        <div className="status-strip-title">
          <h1>Mi cuenta</h1>
          {isAccountHolder && (homeAddress || homeZone) && (
            <div className="address-chip">
              <MapPin size={14} aria-hidden="true" />
              <span>
                {homeAddress ?? 'Domicilio registrado'}
                {homeZone ? ` · ${homeZone.name}` : ''}
              </span>
            </div>
          )}
        </div>
        <span className="updated-stamp">
          {user.fullName} · {profileLabel}
        </span>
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

      {isAccountHolder && user.verificationStatus === 'PENDING' && (
        <div className="pending-account-banner" role="status">
          <AlertTriangle size={16} aria-hidden="true" />
          <div>
            <strong>{messages.auth.pendingVerificationTitle}</strong>
            <span>
              {messages.auth.pendingVerificationBody}
              {user.customerNumber ? ` Código: ${user.customerNumber}.` : ''}
            </span>
          </div>
        </div>
      )}

      {isAccountHolder ? (
        <>
          <CitizenServiceSummary
            overviewLoading={overviewQuery.isLoading}
            complaintsLoading={complaintsQuery.isLoading}
            hasOverview={Boolean(overview)}
            homeZone={homeZone}
            zoneNotices={zoneNotices}
            zoneCutsCount={zoneCutsCount}
            totalComplaints={totalComplaints}
            customerNumber={user.customerNumber}
          />

          <section className="citizen-dashboard-grid">
            <NewComplaintForm
              categories={categoriesQuery.data ?? []}
              categoriesLoading={categoriesQuery.isLoading}
              categoryId={categoryId}
              description={description}
              touched={complaintTouched}
              errors={complaintErrors}
              isSubmitting={createComplaintMutation.isPending}
              onCategoryChange={setCategoryId}
              onDescriptionChange={setDescription}
              onBlurField={(field) => setComplaintTouched((prev) => ({ ...prev, [field]: true }))}
              onSubmit={handleComplaintSubmit}
            />

            <CitizenComplaintsList
              complaints={allComplaints}
              totalComplaints={totalComplaints}
              isLoading={complaintsQuery.isLoading}
              isError={complaintsQuery.isError}
              hasNextPage={Boolean(hasNextPage)}
              isFetchingNextPage={isFetchingNextPage}
              onRetry={() => void complaintsQuery.refetch()}
              onLoadMore={() => void fetchNextPage()}
            />
          </section>
        </>
      ) : (
        <section className="card">
          <p>
            Sesión iniciada como <strong>{user.fullName}</strong> ({profileLabel}). Usá el menú
            superior para ir a tu panel.
          </p>
        </section>
      )}
    </main>
  );
}
