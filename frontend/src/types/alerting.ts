import type { ServiceCondition } from './network';

export interface PublicAlert {
  id: string;
  zoneId: string | null;
  zoneCode: string | null;
  zoneName: string | null;
  severity: 'WARNING' | 'CRITICAL';
  status: 'OPEN' | 'ACKNOWLEDGED' | 'RESOLVED';
  derivedZoneStatus: string;
  serviceCondition?: ServiceCondition;
  publicMessage: string;
  openedAt: string;
  resolvedAt: string | null;
}

export interface OperatorAlert {
  id: string;
  scopeType: string;
  scopeId: string;
  tankCode: string | null;
  zoneId: string | null;
  zoneCode: string | null;
  zoneName: string | null;
  ruleType: string;
  severity: 'WARNING' | 'CRITICAL';
  status: 'OPEN' | 'ACKNOWLEDGED' | 'RESOLVED';
  observedValue: number;
  thresholdValue: number;
  message: string;
  publicMessage: string;
  openedAt: string;
  resolvedAt: string | null;
}

export interface AlertRule {
  id: string;
  ruleType: string;
  thresholdValue: number;
  confirmationReadings: number;
  severity: string;
  enabled: boolean;
}
