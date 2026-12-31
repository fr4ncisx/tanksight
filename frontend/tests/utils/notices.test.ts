import { describe, expect, it } from 'bun:test';
import type { PublicOverview } from '../../src/types/network';
import {
  buildZoneNotices,
  friendlyRoleLabel,
  readSeenNoticeIds,
  saveSeenNoticeIds
} from '../../src/utils/notices';

const BASE_OVERVIEW: PublicOverview = {
  updatedAt: '2026-12-26T10:00:00Z',
  totalZones: 2,
  normalZones: 1,
  atRiskZones: 0,
  outOfServiceZones: 1,
  scheduledCutZones: 1,
  activeAlertsCount: 1,
  totalInflowM3h: 900,
  totalOutflowM3h: 850,
  totalInflowLs: 250,
  totalOutflowLs: 236,
  zones: [
    {
      id: 'z1',
      code: 'ZONE-CENTRO',
      name: 'Centro',
      polygonGeoJson: '{}',
      status: 'OUT_OF_SERVICE',
      activeAlertsCount: 1,
      updatedAt: '2026-12-26T10:00:00Z'
    },
    {
      id: 'z2',
      code: 'ZONE-NORTE',
      name: 'Zona Norte',
      polygonGeoJson: '{}',
      status: 'AT_RISK',
      activeAlertsCount: 0,
      updatedAt: '2026-12-26T10:00:00Z'
    }
  ],
  activeAlerts: [
    {
      id: 'a1',
      zoneId: 'z1',
      zoneCode: 'ZONE-CENTRO',
      zoneName: 'Centro',
      severity: 'CRITICAL',
      status: 'OPEN',
      derivedZoneStatus: 'OUT_OF_SERVICE',
      publicMessage: 'Interrupción por reparación en cañería',
      openedAt: '2026-12-26T09:30:00Z',
      resolvedAt: null
    }
  ],
  activeCuts: [
    {
      id: 'c1',
      zoneId: 'z1',
      zoneCode: 'ZONE-CENTRO',
      zoneName: 'Centro',
      startsAt: '2026-12-26T12:00:00Z',
      endsAt: '2026-12-26T16:00:00Z',
      reason: 'Mantenimiento programado',
      status: 'SCHEDULED'
    }
  ]
};

describe('notices helpers', () => {
  it('maps internal role codes to human-friendly Spanish labels', () => {
    expect(friendlyRoleLabel('CITIZEN')).toBe('Titular de servicio');
    expect(friendlyRoleLabel('CREW')).toBe('Equipo de campo');
    expect(friendlyRoleLabel('OPERATOR')).toBe('Operación');
    expect(friendlyRoleLabel('ADMIN')).toBe('Administración');
  });

  it('builds official notices only for the matching home zone', () => {
    expect(buildZoneNotices(null, 'ZONE-CENTRO')).toEqual([]);
    expect(buildZoneNotices(BASE_OVERVIEW, null)).toEqual([]);

    const centro = buildZoneNotices(BASE_OVERVIEW, 'ZONE-CENTRO');
    expect(centro.map((n) => n.id)).toEqual(['alert:a1', 'cut:c1']);

    const norte = buildZoneNotices(BASE_OVERVIEW, 'ZONE-NORTE');
    expect(norte).toHaveLength(1);
    expect(norte[0].id).toBe('status:ZONE-NORTE:risk');
  });

  it('adds out-of-service fallback when no critical alert exists', () => {
    const withoutAlerts: PublicOverview = { ...BASE_OVERVIEW, activeAlerts: [], activeCuts: [] };
    const centro = buildZoneNotices(withoutAlerts, 'ZONE-CENTRO');
    expect(centro).toHaveLength(1);
    expect(centro[0].id).toBe('status:ZONE-CENTRO:out');
  });

  it('persists and reads seen notice IDs in localStorage', () => {
    const store = new Map<string, string>();
    const prev = Object.getOwnPropertyDescriptor(globalThis, 'localStorage');
    Object.defineProperty(globalThis, 'localStorage', {
      configurable: true,
      value: {
        getItem: (k: string) => store.get(k) ?? null,
        setItem: (k: string, v: string) => {
          store.set(k, v);
        },
        clear: () => store.clear()
      }
    });
    try {
      expect(readSeenNoticeIds('ZONE-CENTRO').size).toBe(0);
      saveSeenNoticeIds('ZONE-CENTRO', ['alert:a1', 'cut:c1']);
      const loaded = readSeenNoticeIds('ZONE-CENTRO');
      expect(loaded.has('alert:a1')).toBe(true);
      expect(loaded.has('cut:c1')).toBe(true);
    } finally {
      if (prev) {
        Object.defineProperty(globalThis, 'localStorage', prev);
      } else {
        delete (globalThis as { localStorage?: unknown }).localStorage;
      }
    }
  });
});
