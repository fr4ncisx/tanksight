import type { PublicAlert, OperatorAlert } from './alerting';

export interface PublicTank {
  id: string;
  code: string;
  name: string;
  latitude: number;
  longitude: number;
  dataConfidence: string;
  inflowM3h?: number;
  outflowM3h?: number;
}

export interface PublicZone {
  id: string;
  code: string;
  name: string;
  tankId?: string;
  polygonGeoJson: string;
  status: 'NORMAL' | 'AT_RISK' | 'OUT_OF_SERVICE' | 'SCHEDULED_CUT';
  activeAlertsCount: number;
  updatedAt: string;
}

export interface OperatorZone extends PublicZone {
  tankId?: string;
}

export interface ScheduledCut {
  id: string;
  zoneId: string;
  zoneCode: string;
  zoneName: string;
  startsAt: string;
  endsAt: string;
  reason: string;
  status: 'SCHEDULED' | 'ACTIVE' | 'COMPLETED' | 'CANCELLED';
}

export interface PublicOverview {
  updatedAt: string;
  totalZones: number;
  normalZones: number;
  atRiskZones: number;
  outOfServiceZones: number;
  scheduledCutZones: number;
  activeAlertsCount: number;
  totalInflowM3h: number;
  totalOutflowM3h: number;
  totalInflowLs: number;
  totalOutflowLs: number;
  zones: PublicZone[];
  tanks?: PublicTank[];
  activeAlerts: PublicAlert[];
  activeCuts: ScheduledCut[];
}

export interface TankSnapshot {
  id: string;
  code: string;
  name: string;
  latitude: number;
  longitude: number;
  maxHeightMeters: number;
  maxCapacityM3: number;
  inflowM3h: number;
  outflowM3h: number;
  inflowLs: number;
  outflowLs: number;
  levelMeters: number;
  levelPct: number;
  volumeM3: number;
  etaMinutes: number | null;
  netFlowM3h: number;
  dataConfidence: string;
  sampledAt: string;
}

export interface OperatorDashboard {
  updatedAt: string;
  summary: PublicOverview;
  tanks: TankSnapshot[];
  alerts: OperatorAlert[];
  zones?: OperatorZone[];
  activeCuts: ScheduledCut[];
}
