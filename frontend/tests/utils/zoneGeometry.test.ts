import { describe, expect, it } from 'bun:test';
import {
  findZoneCodeForPoint,
  isPointInRing,
  parseZoneRing
} from '../../src/utils/zoneGeometry';

const RECT_GEOJSON = JSON.stringify({
  type: 'Polygon',
  coordinates: [
    [
      [-60.77, -31.68],
      [-60.76, -31.68],
      [-60.76, -31.69],
      [-60.77, -31.69],
      [-60.77, -31.68]
    ]
  ]
});

const SECOND_RECT_GEOJSON = JSON.stringify({
  type: 'Polygon',
  coordinates: [
    [
      [-60.76, -31.68],
      [-60.75, -31.68],
      [-60.75, -31.69],
      [-60.76, -31.69],
      [-60.76, -31.68]
    ]
  ]
});

describe('zoneGeometry', () => {
  it('parses valid Polygon GeoJSON into [lat, lng] rings and rejects invalid input', () => {
    const ring = parseZoneRing(RECT_GEOJSON);
    expect(ring).toHaveLength(5);
    expect(ring?.[0]).toEqual([-31.68, -60.77]);

    expect(parseZoneRing('not-json')).toBeNull();
    expect(
      parseZoneRing(JSON.stringify({ type: 'Point', coordinates: [-60.77, -31.68] }))
    ).toBeNull();
    expect(
      parseZoneRing(JSON.stringify({ type: 'Polygon', coordinates: [[[-60.77, -31.68]]] }))
    ).toBeNull();
  });

  it('detects whether a coordinate falls inside a zone polygon', () => {
    const ring = parseZoneRing(RECT_GEOJSON);
    expect(ring).not.toBeNull();
    expect(isPointInRing([-31.685, -60.765], ring!)).toBe(true);
    expect(isPointInRing([-31.67, -60.765], ring!)).toBe(false);

    const zones = [
      { code: 'ZONE-A', polygonGeoJson: RECT_GEOJSON },
      { code: 'ZONE-B', polygonGeoJson: SECOND_RECT_GEOJSON },
      { code: 'ZONE-INVALID', polygonGeoJson: '{}' }
    ];
    expect(findZoneCodeForPoint(-31.685, -60.765, zones)).toBe('ZONE-A');
    expect(findZoneCodeForPoint(-31.685, -60.755, zones)).toBe('ZONE-B');
    expect(findZoneCodeForPoint(-31.65, -60.78, zones)).toBeNull();
  });
});
