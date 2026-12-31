import type { PublicOverview } from '../types/network';

export const FRIENDLY_ROLE_LABEL: Record<string, string> = {
  ADMIN: 'Administración',
  OPERATOR: 'Operación',
  CREW: 'Equipo de campo',
  CITIZEN: 'Titular de servicio'
};

export function friendlyRoleLabel(role: string): string {
  return FRIENDLY_ROLE_LABEL[role] ?? role;
}

export interface OfficialNotice {
  id: string;
  kind: 'alert' | 'cut' | 'status';
  severity: 'critical' | 'warning' | 'cut';
  title: string;
  detail: string;
  meta?: string;
}

function formatWindow(startsAt: string, endsAt: string): string {
  const fmt = (iso: string) =>
    new Date(iso).toLocaleString('es-AR', {
      day: '2-digit',
      month: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      hour12: false
    });
  return `${fmt(startsAt)} — ${fmt(endsAt)}`;
}

export function buildZoneNotices(
  overview: PublicOverview | null | undefined,
  zoneCode: string | null | undefined
): OfficialNotice[] {
  if (!overview || !zoneCode) {
    return [];
  }
  const notices: OfficialNotice[] = [];
  const zone = overview.zones.find((z) => z.code === zoneCode);

  for (const alert of overview.activeAlerts) {
    if (alert.zoneCode === zoneCode && alert.status !== 'RESOLVED') {
      notices.push({
        id: `alert:${alert.id}`,
        kind: 'alert',
        severity: alert.severity === 'CRITICAL' ? 'critical' : 'warning',
        title: alert.severity === 'CRITICAL' ? 'Aviso oficial urgente' : 'Aviso oficial de servicio',
        detail: alert.publicMessage,
        meta: zone?.name ?? alert.zoneName ?? undefined
      });
    }
  }

  for (const cut of overview.activeCuts) {
    if (cut.zoneCode === zoneCode && (cut.status === 'ACTIVE' || cut.status === 'SCHEDULED')) {
      notices.push({
        id: `cut:${cut.id}`,
        kind: 'cut',
        severity: 'cut',
        title: cut.status === 'ACTIVE' ? 'Corte programado en curso' : 'Corte programado próximo',
        detail: cut.reason,
        meta: formatWindow(cut.startsAt, cut.endsAt)
      });
    }
  }

  if (
    zone &&
    zone.status === 'OUT_OF_SERVICE' &&
    !notices.some((n) => n.kind === 'alert' && n.severity === 'critical')
  ) {
    notices.push({
      id: `status:${zone.code}:out`,
      kind: 'status',
      severity: 'critical',
      title: 'Servicio interrumpido en tu sector',
      detail: 'Se registran trabajos para restablecer el suministro habitual.',
      meta: zone.name
    });
  } else if (
    zone &&
    zone.status === 'AT_RISK' &&
    !notices.some((n) => n.kind === 'alert')
  ) {
    notices.push({
      id: `status:${zone.code}:risk`,
      kind: 'status',
      severity: 'warning',
      title: 'Posible baja presión en tu sector',
      detail: 'El suministro opera con presión reducida de forma transitoria.',
      meta: zone.name
    });
  }

  return notices;
}

export function readSeenNoticeIds(zoneCode: string): Set<string> {
  try {
    const raw = localStorage.getItem(`ts_seen_notices:${zoneCode}`);
    if (!raw) return new Set();
    const parsed = JSON.parse(raw) as unknown;
    return Array.isArray(parsed) ? new Set(parsed.filter((v): v is string => typeof v === 'string')) : new Set();
  } catch {
    return new Set();
  }
}

export function saveSeenNoticeIds(zoneCode: string, ids: string[]): void {
  try {
    localStorage.setItem(`ts_seen_notices:${zoneCode}`, JSON.stringify(ids.slice(0, 100)));
  } catch {
    return;
  }
}
