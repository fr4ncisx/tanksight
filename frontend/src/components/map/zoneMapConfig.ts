import type { PublicTank, PublicZone, TankSnapshot } from '../../types/network';

export type AnyTank = PublicTank | TankSnapshot;
export type StreetNetworkMap = Record<string, [number, number][][]>;
export type BoundaryLabel = { text: string; lat: number; lng: number };
export type BoundaryLabelsMap = Record<string, BoundaryLabel[]>;

export const SANTO_TOME_CENTER: [number, number] = [-31.676, -60.772];
export const STREET_LABEL_MIN_ZOOM = 15;
export const MAP_MIN_ZOOM = 12;
export const MAP_MAX_ZOOM = 18;
export const WHEEL_ZOOM_DEBOUNCE_MS = 120;
export const WHEEL_HINT_DURATION_MS = 1400;

export const STATUS_TOKEN: Record<PublicZone['status'], string> = {
  NORMAL: '--status-normal',
  AT_RISK: '--status-at-risk',
  OUT_OF_SERVICE: '--status-out',
  SCHEDULED_CUT: '--status-cut'
};

export const TOWER_WIDTH_BY_ZOOM: Record<number, number> = {
  12: 24,
  13: 28,
  14: 32,
  15: 36,
  16: 40,
  17: 44,
  18: 48
};
