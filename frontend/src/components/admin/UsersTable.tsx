import { ErrorState } from '../ErrorState';
import { InfiniteListFooter } from '../InfiniteListFooter';
import { SkeletonBlock } from '../Loading';
import { messages } from '../../i18n/es-AR';
import type { UserSummary } from '../../types/identity';
import { friendlyRoleLabel } from '../../utils/notices';

interface UsersTableProps {
  users: UserSummary[];
  totalUsers: number;
  pageSize: number;
  isLoading: boolean;
  isError: boolean;
  hasNextPage: boolean;
  isFetchingNextPage: boolean;
  onRetry: () => void;
  onLoadMore: () => void;
}

export function UsersTable({
  users,
  totalUsers,
  pageSize,
  isLoading,
  isError,
  hasNextPage,
  isFetchingNextPage,
  onRetry,
  onLoadMore
}: UsersTableProps) {
  return (
    <section className="card">
      <div className="complaints-card-head">
        <h2>{messages.admin.usersTitle}</h2>
        {!isLoading && totalUsers > 0 && (
          <span className="muted mono">
            Mostrando {users.length} de {totalUsers}
          </span>
        )}
      </div>
      {isLoading ? (
        <SkeletonBlock height={160} />
      ) : isError ? (
        <ErrorState
          kind="error"
          compact
          title="No pudimos cargar los usuarios"
          description="Revisá tu conexión e intentá nuevamente."
          onRetry={onRetry}
        />
      ) : (
        <>
          <div className="table-scroll">
            <table className="responsive-table">
              <thead>
                <tr>
                  <th>Nombre</th>
                  <th>Email</th>
                  <th>Roles</th>
                  <th>Cliente</th>
                  <th>Padrón</th>
                  <th>Estado</th>
                </tr>
              </thead>
              <tbody>
                {users.map((u) => (
                  <tr key={u.id}>
                    <td data-label="Nombre">{u.fullName}</td>
                    <td className="mono" data-label="Email">
                      {u.email}
                    </td>
                    <td data-label="Roles">{u.roles.map(friendlyRoleLabel).join(', ')}</td>
                    <td className="mono" data-label="Cliente">
                      {u.customerNumber ?? '—'}
                    </td>
                    <td data-label="Padrón">
                      {u.roles.includes('CITIZEN')
                        ? u.verificationStatus === 'PENDING'
                          ? 'Pendiente'
                          : 'Verificada'
                        : '—'}
                    </td>
                    <td data-label="Estado">{u.enabled ? 'Activo' : 'Inactivo'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {totalUsers > pageSize && (
            <InfiniteListFooter
              hasNextPage={hasNextPage}
              isFetchingNextPage={isFetchingNextPage}
              onLoadMore={onLoadMore}
              loadingLabel="Cargando más usuarios..."
              loadMoreLabel="Cargar más usuarios"
              endLabel="No hay más usuarios para mostrar."
            />
          )}
        </>
      )}
    </section>
  );
}
