import { messages } from '../../i18n/es-AR';

export const SCENARIO_OPTIONS = [
  'NORMAL',
  'INFLOW_DROP',
  'TANK_DRAIN',
  'RECOVERY',
  'SCHEDULED_CUT'
] as const;

export function scenarioLabel(code: string): string {
  return messages.admin.scenarios[code as keyof typeof messages.admin.scenarios] ?? code;
}

export function ruleTypeLabel(code: string): string {
  return messages.admin.ruleTypes[code as keyof typeof messages.admin.ruleTypes] ?? code;
}

export function severityLabel(code: string): string {
  return messages.severity[code as keyof typeof messages.severity] ?? code;
}
