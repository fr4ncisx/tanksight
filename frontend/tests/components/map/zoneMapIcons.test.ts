import { describe, expect, it } from 'bun:test';
import {
  createStreetPillIcon,
  createTankDivIcon
} from '../../../src/components/map/zoneMapIcons';
import type { PublicTank, TankSnapshot } from '../../../src/types/network';

const PUBLIC_TOWER: PublicTank = {
  id: 't-1',
  code: 'ST-T01',
  name: 'Tanque Central',
  latitude: -31.66,
  longitude: -60.77,
  dataConfidence: 'VERIFIED'
};

const OPERATIONAL_CISTERN: TankSnapshot = {
  id: 'c-1',
  code: 'ST-C01',
  name: 'Cisterna Sur',
  latitude: -31.68,
  longitude: -60.76,
  maxHeightMeters: 5,
  maxCapacityM3: 7000,
  inflowM3h: 320,
  outflowM3h: 310,
  inflowLs: 88.8,
  outflowLs: 86.1,
  levelMeters: 3.5,
  levelPct: 70,
  volumeM3: 4900,
  etaMinutes: null,
  netFlowM3h: 10,
  dataConfidence: 'VERIFIED',
  sampledAt: '2026-12-30T15:00:00Z'
};

describe('zoneMapIcons', () => {
  it('builds elevated tower and cistern DivIcons for public and operational views', () => {
    const towerIcon = createTankDivIcon(PUBLIC_TOWER, 'NORMAL', true, false, 14);
    expect(towerIcon.options.html).toContain('is-public');
    expect(towerIcon.options.html).toContain('is-active');
    expect(towerIcon.options.html).toContain('Tanque Central');

    const cisternIcon = createTankDivIcon(OPERATIONAL_CISTERN, 'AT_RISK', false, true, 16);
    expect(cisternIcon.options.html).toContain('is-dimmed');
    expect(cisternIcon.options.html).toContain('ST-C01 · 70%');
  });

  it('escapes HTML inside street pill icons', () => {
    const pill = createStreetPillIcon('Av. <7 de Marzo>');
    expect(pill.options.html).toContain('Av. &lt;7 de Marzo&gt;');
  });
});
