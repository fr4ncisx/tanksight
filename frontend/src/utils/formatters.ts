import type { PublicOverview } from '../types/network';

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

export function aqueductInflowStatus(
  overview: PublicOverview,
  averageInflowM3h: number | null
): { label: string; toneClass: string } {
  if (overview.totalInflowM3h <= 0) {
    return { label: 'Sin ingreso', toneClass: 'status-out' };
  }
  if (
    averageInflowM3h !== null &&
    averageInflowM3h > 0 &&
    overview.totalInflowM3h < averageInflowM3h * 0.7
  ) {
    return { label: 'Ingreso reducido', toneClass: 'status-at-risk' };
  }
  if (overview.totalInflowM3h < overview.totalOutflowM3h * 0.7) {
    return { label: 'Anomalía de caudal', toneClass: 'status-at-risk' };
  }
  return { label: 'Ingreso normal', toneClass: 'status-normal' };
}
