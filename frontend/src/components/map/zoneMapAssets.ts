import type { BoundaryLabelsMap, StreetNetworkMap } from './zoneMapConfig';

let cachedStreets: StreetNetworkMap | null = null;
let cachedLabels: BoundaryLabelsMap | null = null;
let mapAssetsPromise: Promise<{
  streets: StreetNetworkMap | null;
  labels: BoundaryLabelsMap | null;
}> | null = null;

export function getCachedMapAssets() {
  return { streets: cachedStreets, labels: cachedLabels };
}

export function loadMapAssets() {
  if (cachedStreets && cachedLabels) {
    return Promise.resolve({ streets: cachedStreets, labels: cachedLabels });
  }
  if (!mapAssetsPromise) {
    mapAssetsPromise = Promise.all([
      fetch('/data/santo-tome-streets.json', { credentials: 'same-origin' })
        .then((res) => (res.ok ? (res.json() as Promise<StreetNetworkMap>) : null))
        .catch(() => null),
      fetch('/data/santo-tome-labels.json', { credentials: 'same-origin' })
        .then((res) => (res.ok ? (res.json() as Promise<BoundaryLabelsMap>) : null))
        .catch(() => null)
    ]).then(([streets, labels]) => {
      cachedStreets = streets;
      cachedLabels = labels;
      return { streets, labels };
    });
  }
  return mapAssetsPromise;
}
