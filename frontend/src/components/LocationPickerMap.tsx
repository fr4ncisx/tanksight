import { useEffect, useRef, useState } from 'react';
import L from 'leaflet';
import { messages } from '../i18n/es-AR';
import { findZoneCodeForPoint, parseZoneRing } from '../utils/zoneGeometry';
import { MAP_MAX_ZOOM, MAP_MIN_ZOOM, SANTO_TOME_CENTER } from './map/zoneMapConfig';
import { readTokenColor, supportsHover } from '../utils/dom';

const PICKER_INITIAL_ZOOM = 13;

export interface PickedZoneResult {
  lat: number;
  lng: number;
  zoneCode: string | null;
}

interface LocationPickerMapProps {
  zones: ReadonlyArray<{ code: string; polygonGeoJson: string }>;
  selectedZoneCode: string;
  labelByCode: Record<string, string>;
  onPickLocation: (result: PickedZoneResult) => void;
}

function prefersReducedMotion(): boolean {
  return (
    typeof window !== 'undefined' &&
    typeof window.matchMedia === 'function' &&
    window.matchMedia('(prefers-reduced-motion: reduce)').matches
  );
}

const PIN_ICON = L.divIcon({
  className: 'location-picker-pin-wrap',
  html: '<span class="location-picker-pin"></span>',
  iconSize: [24, 24],
  iconAnchor: [12, 12]
});

export function LocationPickerMap({
  zones,
  selectedZoneCode,
  labelByCode,
  onPickLocation
}: LocationPickerMapProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<L.Map | null>(null);
  const polygonsLayerRef = useRef<L.LayerGroup | null>(null);
  const polygonByCodeRef = useRef<Map<string, L.Polygon>>(new Map());
  const markerRef = useRef<L.Marker | null>(null);
  const zonesRef = useRef(zones);
  const onPickRef = useRef(onPickLocation);
  const lastPickSourceRef = useRef<'map' | 'select' | null>(null);
  const hasFitAllRef = useRef(false);
  const [tileState, setTileState] = useState<'loading' | 'ready' | 'error'>('loading');

  useEffect(() => {
    zonesRef.current = zones;
    onPickRef.current = onPickLocation;
  }, [zones, onPickLocation]);

  useEffect(() => {
    const element = containerRef.current;
    if (!element || mapRef.current) {
      return;
    }

    const map = L.map(element, {
      center: SANTO_TOME_CENTER,
      zoom: PICKER_INITIAL_ZOOM,
      minZoom: MAP_MIN_ZOOM,
      maxZoom: MAP_MAX_ZOOM,
      zoomControl: false,
      attributionControl: true
    });

    L.control
      .zoom({
        position: 'topleft',
        zoomInTitle: 'Acercar mapa',
        zoomOutTitle: 'Alejar mapa'
      })
      .addTo(map);

    const tileLayer = L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: MAP_MAX_ZOOM,
      attribution: '&copy; OpenStreetMap'
    });
    tileLayer.on('loading', () => setTileState('loading'));
    tileLayer.on('load', () => setTileState('ready'));
    tileLayer.on('tileerror', () => setTileState('error'));
    tileLayer.addTo(map);

    const polygonsLayer = L.layerGroup().addTo(map);
    polygonsLayerRef.current = polygonsLayer;

    map.on('click', (event: L.LeafletMouseEvent) => {
      const { lat, lng } = event.latlng;
      if (markerRef.current) {
        markerRef.current.setLatLng([lat, lng]);
      } else {
        markerRef.current = L.marker([lat, lng], {
          icon: PIN_ICON,
          interactive: false
        }).addTo(map);
      }
      const zoneCode = findZoneCodeForPoint(lat, lng, zonesRef.current);
      lastPickSourceRef.current = 'map';
      onPickRef.current({ lat, lng, zoneCode });
    });

    mapRef.current = map;
    const polygonByCode = polygonByCodeRef.current;

    return () => {
      markerRef.current = null;
      polygonsLayerRef.current = null;
      polygonByCode.clear();
      map.remove();
      mapRef.current = null;
    };
  }, []);

  useEffect(() => {
    const group = polygonsLayerRef.current;
    const map = mapRef.current;
    if (!group || !map) {
      return;
    }

    const brandColor = readTokenColor('--brand-primary', 'currentColor');
    const borderColor = readTokenColor('--ink-muted', 'currentColor');
    const hoverEnabled = supportsHover();
    group.clearLayers();
    polygonByCodeRef.current.clear();

    const allPolygons: L.Polygon[] = [];
    for (const zone of zones) {
      const ring = parseZoneRing(zone.polygonGeoJson);
      if (!ring) {
        continue;
      }
      const isSelected = zone.code === selectedZoneCode;
      const label = labelByCode[zone.code] ?? zone.code;
      const polygon = L.polygon(ring, {
        color: isSelected ? brandColor : borderColor,
        weight: isSelected ? 2.5 : 1.25,
        dashArray: isSelected ? undefined : '5 5',
        fillColor: isSelected ? brandColor : borderColor,
        fillOpacity: isSelected ? 0.2 : 0.05,
        interactive: true
      });
      if (hoverEnabled) {
        polygon.bindTooltip(label, { sticky: true, direction: 'top', opacity: 0.94 });
      }
      polygon.addTo(group);
      polygonByCodeRef.current.set(zone.code, polygon);
      allPolygons.push(polygon);
    }

    if (selectedZoneCode && lastPickSourceRef.current !== 'map') {
      const targetPolygon = polygonByCodeRef.current.get(selectedZoneCode);
      if (targetPolygon) {
        map.fitBounds(targetPolygon.getBounds(), {
          padding: [24, 24],
          maxZoom: 15,
          animate: !prefersReducedMotion()
        });
      }
    } else if (!selectedZoneCode && !hasFitAllRef.current && allPolygons.length > 0) {
      const allBounds = L.featureGroup(allPolygons).getBounds();
      if (allBounds.isValid()) {
        map.fitBounds(allBounds, { padding: [16, 16], maxZoom: 13, animate: false });
        hasFitAllRef.current = true;
      }
    }
    lastPickSourceRef.current = null;
  }, [zones, selectedZoneCode, labelByCode]);

  return (
    <div className="map-shell location-picker-shell">
      <div
        ref={containerRef}
        className="location-picker-map"
        role="region"
        aria-label={messages.auth.mapPickerAria}
      />
      {tileState !== 'ready' && (
        <span className="map-tile-status" role="status">
          {tileState === 'error'
            ? messages.auth.mapPickerTilesError
            : messages.auth.mapPickerTilesLoading}
        </span>
      )}
    </div>
  );
}
