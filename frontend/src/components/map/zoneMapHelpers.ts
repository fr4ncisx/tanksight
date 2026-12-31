import { messages } from '../../i18n/es-AR';
import type { OperatorZone, PublicZone, TankSnapshot } from '../../types/network';
import {
  MAP_MAX_ZOOM,
  MAP_MIN_ZOOM,
  TOWER_WIDTH_BY_ZOOM,
  type AnyTank
} from './zoneMapConfig';

export function wheelZoomHintText(): string {
  const isMac =
    typeof navigator !== 'undefined' &&
    /Mac|iPhone|iPad|iPod/i.test(navigator.platform || navigator.userAgent);
  return isMac ? messages.portal.wheelZoomHintMac : messages.portal.wheelZoomHint;
}

export function isOperationalTank(tank: AnyTank): tank is TankSnapshot {
  return 'levelPct' in tank && typeof tank.levelPct === 'number';
}

import { readTokenColor, supportsHover } from '../../utils/dom';

export { readTokenColor, supportsHover };

export function tankLevelToken(levelPct: number): string {
  if (levelPct <= 25) return 'var(--status-out)';
  if (levelPct <= 50) return 'var(--status-at-risk)';
  return 'var(--status-normal)';
}

export function formatCutWindow(startsAt: string, endsAt: string): string {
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

export function deriveTankZoneStatus(coveredZones: OperatorZone[]): PublicZone['status'] {
  if (coveredZones.some((z) => z.status === 'OUT_OF_SERVICE')) return 'OUT_OF_SERVICE';
  if (coveredZones.some((z) => z.status === 'SCHEDULED_CUT')) return 'SCHEDULED_CUT';
  if (coveredZones.some((z) => z.status === 'AT_RISK')) return 'AT_RISK';
  return 'NORMAL';
}

export function isCisternAsset(tank: AnyTank): boolean {
  return (
    tank.code.startsWith('ST-C') ||
    (!tank.code.startsWith('ST-T') && tank.name.toLowerCase().startsWith('cisterna'))
  );
}

export function towerDimensionsForZoom(zoom: number): { width: number; height: number } {
  const clamped = Math.max(MAP_MIN_ZOOM, Math.min(MAP_MAX_ZOOM, Math.round(zoom)));
  const width = TOWER_WIDTH_BY_ZOOM[clamped] ?? 32;
  return { width, height: Math.round((width * 54) / 44) };
}

export function escapeHtml(text: string): string {
  return text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}
