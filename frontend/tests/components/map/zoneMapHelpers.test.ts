import { describe, expect, it } from 'bun:test';
import {
  deriveTankZoneStatus,
  escapeHtml,
  formatCutWindow,
  isCisternAsset,
  tankLevelToken,
  towerDimensionsForZoom
} from '../../../src/components/map/zoneMapHelpers';
import type { OperatorZone } from '../../../src/types/network';

function zoneWithStatus(status: OperatorZone['status']): OperatorZone {
  return {
    id: status,
    code: status,
    name: status,
    polygonGeoJson: '{}',
    status,
    activeAlertsCount: 0,
    updatedAt: '2026-12-30T10:00:00Z'
  };
}

describe('zoneMapHelpers', () => {
  it('escapes HTML special characters and formats cut windows', () => {
    expect(escapeHtml('<script>"a&b"</script>')).toBe('&lt;script&gt;&quot;a&amp;b&quot;&lt;/script&gt;');
    expect(formatCutWindow('2026-12-30T12:00:00Z', '2026-12-30T15:00:00Z')).toContain('—');
  });

  it('derives tank status priority and color tokens', () => {
    expect(deriveTankZoneStatus([zoneWithStatus('NORMAL'), zoneWithStatus('AT_RISK')])).toBe('AT_RISK');
    expect(deriveTankZoneStatus([zoneWithStatus('AT_RISK'), zoneWithStatus('SCHEDULED_CUT')])).toBe('SCHEDULED_CUT');
    expect(deriveTankZoneStatus([zoneWithStatus('SCHEDULED_CUT'), zoneWithStatus('OUT_OF_SERVICE')])).toBe('OUT_OF_SERVICE');
    expect(deriveTankZoneStatus([])).toBe('NORMAL');

    expect(tankLevelToken(20)).toBe('var(--status-out)');
    expect(tankLevelToken(40)).toBe('var(--status-at-risk)');
    expect(tankLevelToken(80)).toBe('var(--status-normal)');
  });

  it('classifies cisterns vs elevated towers and computes clamped zoom sizes', () => {
    const cistern = {
      id: 'c1',
      code: 'ST-C01',
      name: 'Cisterna Sur',
      latitude: -31.6,
      longitude: -60.7,
      dataConfidence: 'VERIFIED'
    };
    const tower = {
      id: 't1',
      code: 'ST-T01',
      name: 'Tanque Central',
      latitude: -31.6,
      longitude: -60.7,
      dataConfidence: 'VERIFIED'
    };
    expect(isCisternAsset(cistern)).toBe(true);
    expect(isCisternAsset(tower)).toBe(false);
    expect(towerDimensionsForZoom(10)).toEqual({ width: 24, height: 29 });
    expect(towerDimensionsForZoom(14)).toEqual({ width: 32, height: 39 });
    expect(towerDimensionsForZoom(18).width).toBeGreaterThan(towerDimensionsForZoom(12).width);
  });
});
