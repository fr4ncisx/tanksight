import type { PublicZone, ServiceCondition } from '../types/network';

export function formatNumberAr(value: number, maxFractionDigits = 2): string {
  return new Intl.NumberFormat('es-AR', {
    minimumFractionDigits: 0,
    maximumFractionDigits: maxFractionDigits
  }).format(value);
}

export function formatDate(iso: string): string {
  return new Date(iso).toLocaleDateString('es-AR', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric'
  });
}

export function formatTime(iso?: string): string {
  if (!iso) return '--:--';
  return new Date(iso).toLocaleTimeString('es-AR', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: false
  });
}

export function formatBucketLabel(iso: string, range: '24h' | '7d' | '30d'): string {
  const date = new Date(iso);
  if (range === '24h') {
    return date.toLocaleTimeString('es-AR', {
      hour: '2-digit',
      minute: '2-digit',
      hour12: false
    });
  }
  return date.toLocaleDateString('es-AR', {
    day: '2-digit',
    month: '2-digit'
  });
}

export function formatDateTime(iso: string): string {
  return new Date(iso).toLocaleString('es-AR', {
    day: '2-digit',
    month: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false
  });
}

export function resolveZoneCondition(zone: Pick<PublicZone, 'status' | 'serviceCondition'>): ServiceCondition {
  if (zone.serviceCondition) {
    return zone.serviceCondition;
  }
  switch (zone.status) {
    case 'SCHEDULED_CUT':
      return 'SCHEDULED_CUT';
    case 'OUT_OF_SERVICE':
      return 'SUPPLY_OUTAGE';
    case 'AT_RISK':
      return 'LOW_PRESSURE';
    default:
      return 'NORMAL_PRESSURE';
  }
}
