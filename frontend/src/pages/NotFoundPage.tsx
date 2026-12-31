import { ErrorState } from '../components/ErrorState';

export function NotFoundPage() {
  return (
    <ErrorState
      kind="not-found"
      code="404"
      title="Página no encontrada"
      description="La dirección solicitada no existe o fue movida."
      actionLabel="Volver al estado de red"
      actionTo="/"
      secondaryLabel="Ver cortes y alertas"
      secondaryTo="/cuts"
    />
  );
}
