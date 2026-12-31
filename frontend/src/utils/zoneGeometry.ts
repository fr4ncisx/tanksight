export type LatLngPoint = [number, number];

export function parseZoneRing(geoJson: string): LatLngPoint[] | null {
  try {
    const parsed = JSON.parse(geoJson) as {
      type?: string;
      coordinates?: number[][][];
    };
    const rawRing = parsed.coordinates?.[0];
    if (parsed.type !== 'Polygon' || !rawRing || rawRing.length < 4) {
      return null;
    }
    const ring: LatLngPoint[] = [];
    for (const point of rawRing) {
      if (!Array.isArray(point) || point.length < 2) {
        return null;
      }
      const lng = point[0];
      const lat = point[1];
      if (!Number.isFinite(lat) || !Number.isFinite(lng)) {
        return null;
      }
      ring.push([lat, lng]);
    }
    return ring;
  } catch {
    return null;
  }
}

export function isPointInRing(point: LatLngPoint, ring: LatLngPoint[]): boolean {
  const [lat, lng] = point;
  let inside = false;
  for (let i = 0, j = ring.length - 1; i < ring.length; j = i++) {
    const [latI, lngI] = ring[i];
    const [latJ, lngJ] = ring[j];
    const intersects =
      lngI > lng !== lngJ > lng &&
      lat < ((latJ - latI) * (lng - lngI)) / (lngJ - lngI) + latI;
    if (intersects) {
      inside = !inside;
    }
  }
  return inside;
}

export function findZoneCodeForPoint(
  lat: number,
  lng: number,
  zones: ReadonlyArray<{ code: string; polygonGeoJson: string }>
): string | null {
  for (const zone of zones) {
    const ring = parseZoneRing(zone.polygonGeoJson);
    if (ring && isPointInRing([lat, lng], ring)) {
      return zone.code;
    }
  }
  return null;
}
