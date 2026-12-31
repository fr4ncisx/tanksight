import type { PublicAlert, OperatorAlert } from './alerting';

export type ServiceCondition =
  | 'NORMAL_PRESSURE'
  | 'LOW_PRESSURE'
  | 'SUPPLY_OUTAGE'
  | 'SCHEDULED_CUT'
  | 'EXTERNAL_FAULT'
  | 'OTHER_FAULT';

export interface PublicTank {
  id: string;
  code: string;
  name: string;
  latitude: number;
  longitude: number;
  dataConfidence: string;
}

export interface PublicZone {
  id: string;
  code: string;
  name: string;
  tankId?: string;
  polygonGeoJson: string;
  status: 'NORMAL' | 'AT_RISK' | 'OUT_OF_SERVICE' | 'SCHEDULED_CUT';
  serviceCondition?: ServiceCondition;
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
  overallCondition?: ServiceCondition;
  totalZones: number;
  normalZones: number;
  atRiskZones: number;
  outOfServiceZones: number;
  scheduledCutZones: number;
  activeAlertsCount: number;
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
