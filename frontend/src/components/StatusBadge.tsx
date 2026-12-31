import { messages, type ServiceStatusKey } from '../i18n/es-AR';

const STATUS_CLASS: Record<ServiceStatusKey, string> = {
  NORMAL: 'status-normal',
  AT_RISK: 'status-at-risk',
  OUT_OF_SERVICE: 'status-out',
  SCHEDULED_CUT: 'status-cut'
};

export function StatusBadge({ status }: { status: ServiceStatusKey }) {
  return (
    <span className="status-indicator">
      <span className={`status-dot ${STATUS_CLASS[status]}`} aria-hidden="true" />
      <span>{messages.status[status]}</span>
    </span>
  );
}
