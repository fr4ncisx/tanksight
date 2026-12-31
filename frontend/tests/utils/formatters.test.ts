import { describe, expect, it } from 'bun:test';
import type { PublicOverview } from '../../src/types/network';
import {
  aqueductInflowStatus,
  formatBucketLabel,
  formatDate,
  formatDateTime,
  formatNumberAr,
  formatTime
} from '../../src/utils/formatters';

const BASE_OVERVIEW: PublicOverview = {
  updatedAt: '2026-12-30T10:00:00Z',
  totalZones: 1,
  normalZones: 1,
  atRiskZones: 0,
  outOfServiceZones: 0,
  scheduledCutZones: 0,
  activeAlertsCount: 0,
  totalInflowM3h: 1000,
  totalOutflowM3h: 950,
  totalInflowLs: 277.8,
  totalOutflowLs: 263.9,
  zones: [],
  activeAlerts: [],
  activeCuts: []
};

describe('formatters', () => {
  it('formats numbers, dates, times, and chart buckets in es-AR', () => {
    expect(formatNumberAr(1234.567, 1)).toBe('1.234,6');
    expect(formatTime(undefined)).toBe('--:--');
    expect(formatTime('2026-12-30T15:30:00Z')).toMatch(/\d{2}:\d{2}/);
    expect(formatDate('2026-12-30T15:30:00Z')).toMatch(/\d{2}\/\d{2}\/\d{4}/);
    expect(formatDateTime('2026-12-30T15:30:00Z')).toMatch(/\d{2}\/\d{2}/);
    expect(formatBucketLabel('2026-12-30T15:30:00Z', '24h')).toMatch(/\d{2}:\d{2}/);
    expect(formatBucketLabel('2026-12-30T15:30:00Z', '7d')).toMatch(/\d{2}\/\d{2}/);
  });

  it('derives aqueduct inflow status from thresholds', () => {
    expect(aqueductInflowStatus({ ...BASE_OVERVIEW, totalInflowM3h: 0 }, 1000).label).toBe(
      'Sin ingreso'
    );
    expect(aqueductInflowStatus({ ...BASE_OVERVIEW, totalInflowM3h: 600 }, 1000).label).toBe(
      'Ingreso reducido'
    );
    expect(
      aqueductInflowStatus({ ...BASE_OVERVIEW, totalInflowM3h: 600, totalOutflowM3h: 1000 }, null)
        .label
    ).toBe('Anomalía de caudal');
    expect(aqueductInflowStatus(BASE_OVERVIEW, 1000).label).toBe('Ingreso normal');
  });
});
