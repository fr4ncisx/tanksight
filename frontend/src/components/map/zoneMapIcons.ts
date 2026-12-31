import L from 'leaflet';
import type { PublicZone } from '../../types/network';
import { STATUS_TOKEN, type AnyTank } from './zoneMapConfig';
import {
  escapeHtml,
  isCisternAsset,
  isOperationalTank,
  tankLevelToken,
  towerDimensionsForZoom
} from './zoneMapHelpers';

function buildTowerSvg(width: number, height: number, fillColor: string): string {
  return [
    `<svg class="tank-marker-svg" viewBox="0 0 44 54" width="${width}" height="${height}" fill="none" aria-hidden="true">`,
    `<ellipse cx="22" cy="51" rx="8" ry="2.2" fill="var(--ink-primary)" opacity="0.22"/>`,
    `<path d="M22 50 C22 50 38 35.5 38 21.5 C38 12.4 30.8 5 22 5 C13.2 5 6 12.4 6 21.5 C6 35.5 22 50 22 50 Z" fill="${fillColor}" stroke="var(--surface-card)" stroke-width="2.5" stroke-linejoin="round"/>`,
    `<circle cx="22" cy="21" r="12.5" fill="var(--surface-card)"/>`,
    `<rect x="14.5" y="12.5" width="15" height="7.5" rx="1.5" fill="${fillColor}"/>`,
    `<path d="M13.5 12.5 Q22 8.2 30.5 12.5 Z" fill="${fillColor}"/>`,
    `<path d="M16.5 20 L14.5 29.5 M27.5 20 L29.5 29.5 M16 24.5 L28 24.5 M15.5 27.5 L28.5 21.5 M28.5 27.5 L15.5 21.5" stroke="${fillColor}" stroke-width="1.6" stroke-linecap="round"/>`,
    `</svg>`
  ].join('');
}

function buildCisternSvg(width: number, height: number, fillColor: string): string {
  return [
    `<svg class="tank-marker-svg" viewBox="0 0 44 54" width="${width}" height="${height}" fill="none" aria-hidden="true">`,
    `<ellipse cx="22" cy="51" rx="8" ry="2.2" fill="var(--ink-primary)" opacity="0.22"/>`,
    `<path d="M22 50 C22 50 38 35.5 38 21.5 C38 12.4 30.8 5 22 5 C13.2 5 6 12.4 6 21.5 C6 35.5 22 50 22 50 Z" fill="${fillColor}" stroke="var(--surface-card)" stroke-width="2.5" stroke-linejoin="round"/>`,
    `<circle cx="22" cy="21" r="12.5" fill="var(--surface-card)"/>`,
    `<ellipse cx="22" cy="16" rx="9" ry="2.6" fill="${fillColor}"/>`,
    `<path d="M13 16 V25.5 C13 27 17 28.2 22 28.2 C27 28.2 31 27 31 25.5 V16" fill="${fillColor}" fill-opacity="0.22" stroke="${fillColor}" stroke-width="1.7"/>`,
    `<path d="M14.5 22 Q18.2 20 22 22 T29.5 22" stroke="${fillColor}" stroke-width="1.7" stroke-linecap="round"/>`,
    `</svg>`
  ].join('');
}

export function createTankDivIcon(
  tank: AnyTank,
  zoneStatus: PublicZone['status'],
  isActive: boolean,
  isDimmed: boolean,
  zoom: number
): L.DivIcon {
  const operational = isOperationalTank(tank);
  const safeLevel =
    operational && Number.isFinite(tank.levelPct)
      ? Math.max(4, Math.min(100, Math.round(tank.levelPct)))
      : null;
  const fillColor =
    safeLevel !== null ? tankLevelToken(safeLevel) : `var(${STATUS_TOKEN[zoneStatus]})`;
  const isCistern = isCisternAsset(tank);
  const { width, height } = towerDimensionsForZoom(zoom);
  const stateClasses = [
    'tank-marker',
    !operational ? 'is-public' : '',
    isActive ? 'is-active' : '',
    isDimmed ? 'is-dimmed' : ''
  ]
    .filter(Boolean)
    .join(' ');

  const svg = isCistern
    ? buildCisternSvg(width, height, fillColor)
    : buildTowerSvg(width, height, fillColor);

  const labelText =
    operational && safeLevel !== null ? `${tank.code} · ${safeLevel}%` : tank.name;
  const labelClass = operational ? 'tank-marker-code mono' : 'tank-marker-code';
  const hitWidth = Math.max(44, width);
  const hitHeight = Math.max(44, height);
  const tipRatio = 50 / 54;
  const anchorY = Math.round(hitHeight - (height - height * tipRatio));

  return L.divIcon({
    className: 'tank-div-icon',
    html: `<div class="${stateClasses}" style="width:${hitWidth}px;height:${hitHeight}px;" aria-label="${escapeHtml(tank.name)}">${svg}${operational ? `<span class="${labelClass}">${escapeHtml(labelText)}</span>` : ''}</div>`,
    iconSize: [hitWidth, hitHeight],
    iconAnchor: [Math.round(hitWidth / 2), anchorY],
    tooltipAnchor: [0, -anchorY],
    popupAnchor: [0, -anchorY + 2]
  });
}

export function createStreetPillIcon(text: string): L.DivIcon {
  return L.divIcon({
    className: 'street-pill-wrap',
    html: `<span class="street-pill-label">${escapeHtml(text)}</span>`,
    iconSize: [0, 0],
    iconAnchor: [0, 0]
  });
}
