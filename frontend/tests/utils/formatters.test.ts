import { describe, expect, it } from 'bun:test';
import {
  formatBucketLabel,
  formatDate,
  formatDateTime,
  formatNumberAr,
  formatTime,
  resolveZoneCondition
} from '../../src/utils/formatters';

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

  it('prefers explicit serviceCondition and falls back cleanly from zone status', () => {
    expect(resolveZoneCondition({ status: 'AT_RISK', serviceCondition: 'EXTERNAL_FAULT' })).toBe(
      'EXTERNAL_FAULT'
    );
    expect(resolveZoneCondition({ status: 'AT_RISK', serviceCondition: 'OTHER_FAULT' })).toBe(
      'OTHER_FAULT'
    );
    expect(resolveZoneCondition({ status: 'SCHEDULED_CUT' })).toBe('SCHEDULED_CUT');
    expect(resolveZoneCondition({ status: 'OUT_OF_SERVICE' })).toBe('SUPPLY_OUTAGE');
    expect(resolveZoneCondition({ status: 'AT_RISK' })).toBe('LOW_PRESSURE');
    expect(resolveZoneCondition({ status: 'NORMAL' })).toBe('NORMAL_PRESSURE');
  });
});
