import { messages, type ServiceStatusKey } from '../i18n/es-AR';
import type { ServiceCondition } from '../types/network';

const STATUS_CLASS: Record<ServiceStatusKey, string> = {
  NORMAL: 'status-normal',
  AT_RISK: 'status-at-risk',
  OUT_OF_SERVICE: 'status-out',
  SCHEDULED_CUT: 'status-cut'
};

const CONDITION_CLASS: Record<ServiceCondition, string> = {
  NORMAL_PRESSURE: 'status-normal',
  LOW_PRESSURE: 'status-at-risk',
  SUPPLY_OUTAGE: 'status-out',
  SCHEDULED_CUT: 'status-cut',
  EXTERNAL_FAULT: 'status-out',
  OTHER_FAULT: 'status-at-risk'
};

export function StatusBadge({ status }: { status: ServiceStatusKey }) {
  return (
    <span className="status-indicator">
      <span className={`status-dot ${STATUS_CLASS[status]}`} aria-hidden="true" />
      <span>{messages.status[status]}</span>
    </span>
  );
}

export function ServiceConditionBadge({ condition }: { condition: ServiceCondition }) {
  return (
    <span className="status-indicator">
      <span className={`status-dot ${CONDITION_CLASS[condition]}`} aria-hidden="true" />
      <span>{messages.serviceConditions[condition]}</span>
    </span>
  );
}
