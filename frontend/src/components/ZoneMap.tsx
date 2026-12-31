import { useEffect, useRef, useState } from 'react';
import L from 'leaflet';
import { messages } from '../i18n/es-AR';
import type { OperatorZone, ScheduledCut } from '../types/network';
import { parseZoneRing } from '../utils/zoneGeometry';
import { getCachedMapAssets, loadMapAssets } from './map/zoneMapAssets';
import {
  MAP_MAX_ZOOM,
  MAP_MIN_ZOOM,
  SANTO_TOME_CENTER,
  STATUS_TOKEN,
  STREET_LABEL_MIN_ZOOM,
  WHEEL_HINT_DURATION_MS,
  WHEEL_ZOOM_DEBOUNCE_MS,
  type AnyTank,
  type BoundaryLabelsMap,
  type StreetNetworkMap
} from './map/zoneMapConfig';
import {
  deriveTankZoneStatus,
  escapeHtml,
  formatCutWindow,
  isOperationalTank,
  readTokenColor,
  supportsHover,
  wheelZoomHintText
} from './map/zoneMapHelpers';
import { createStreetPillIcon, createTankDivIcon } from './map/zoneMapIcons';

export function ZoneMap({
  zones,
  tanks,
  cuts,
  heightClass,
  selectedTankId,
  focusedZoneId,
  onSelectTank
}: {
  zones: OperatorZone[];
  tanks?: AnyTank[];
  cuts?: ScheduledCut[];
  heightClass?: string;
  selectedTankId?: string | null;
  focusedZoneId?: string | null;
  onSelectTank?: (tankId: string | null) => void;
}) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<L.Map | null>(null);
  const layerGroupRef = useRef<L.LayerGroup | null>(null);
  const fittedRef = useRef(false);
  const onSelectTankRef = useRef(onSelectTank);
  onSelectTankRef.current = onSelectTank;
  const [hoveredTankId, setHoveredTankId] = useState<string | null>(null);
  const [showWheelHint, setShowWheelHint] = useState(false);
  const [tileState, setTileState] = useState<'loading' | 'ready' | 'error'>('loading');
  const wheelHintTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const lastWheelZoomAtRef = useRef(0);
  const tileErrorsRef = useRef(0);
  const tileLoadsRef = useRef(0);
  const [zoom, setZoom] = useState(14);
  const cached = getCachedMapAssets();
  const [streets, setStreets] = useState<StreetNetworkMap | null>(cached.streets);
  const [labels, setLabels] = useState<BoundaryLabelsMap | null>(cached.labels);

  const activeTankId = hoveredTankId ?? selectedTankId ?? null;

  useEffect(() => {
    let alive = true;
    void loadMapAssets().then((assets) => {
      if (!alive) return;
      if (assets.streets) setStreets(assets.streets);
      if (assets.labels) setLabels(assets.labels);
    });
    return () => {
      alive = false;
    };
  }, []);

  useEffect(() => {
    if (!containerRef.current || mapRef.current) {
      return;
    }
    const container = containerRef.current;
    const map = L.map(container, {
      center: SANTO_TOME_CENTER,
      zoom: 14,
      minZoom: MAP_MIN_ZOOM,
      maxZoom: MAP_MAX_ZOOM,
      zoomSnap: 1,
      scrollWheelZoom: false,
      zoomControl: false
    });
    L.control
      .zoom({
        position: 'topleft',
        zoomInTitle: 'Acercar mapa',
        zoomOutTitle: 'Alejar mapa'
      })
      .addTo(map);
    const tileLayer = L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '&copy; OpenStreetMap contributors',
      minZoom: MAP_MIN_ZOOM,
      maxZoom: MAP_MAX_ZOOM
    }).addTo(map);

    tileLayer.on('loading', () => {
      tileErrorsRef.current = 0;
      tileLoadsRef.current = 0;
      setTileState('loading');
    });
    tileLayer.on('tileload', () => {
      tileLoadsRef.current += 1;
      setTileState('ready');
    });
    tileLayer.on('tileerror', () => {
      tileErrorsRef.current += 1;
      if (tileLoadsRef.current === 0 && tileErrorsRef.current >= 4) {
        setTileState('error');
      }
    });
    tileLayer.on('load', () => {
      setTileState(tileLoadsRef.current > 0 ? 'ready' : 'error');
    });

    const onWheel = (event: WheelEvent) => {
      if (event.deltaY === 0) {
        return;
      }
      if (event.ctrlKey || event.metaKey) {
        event.preventDefault();
        if (wheelHintTimerRef.current) {
          clearTimeout(wheelHintTimerRef.current);
          wheelHintTimerRef.current = null;
        }
        setShowWheelHint(false);
        const now = Date.now();
        if (now - lastWheelZoomAtRef.current < WHEEL_ZOOM_DEBOUNCE_MS) {
          return;
        }
        lastWheelZoomAtRef.current = now;
        const delta = event.deltaY < 0 ? 1 : -1;
        const targetZoom = Math.max(MAP_MIN_ZOOM, Math.min(MAP_MAX_ZOOM, map.getZoom() + delta));
        if (targetZoom !== map.getZoom()) {
          const anchorLatLng = map.containerPointToLatLng(map.mouseEventToContainerPoint(event));
          map.setZoomAround(anchorLatLng, targetZoom, { animate: true });
        }
        return;
      }
      setShowWheelHint(true);
      if (wheelHintTimerRef.current) {
        clearTimeout(wheelHintTimerRef.current);
      }
      wheelHintTimerRef.current = setTimeout(() => {
        setShowWheelHint(false);
        wheelHintTimerRef.current = null;
      }, WHEEL_HINT_DURATION_MS);
    };
    container.addEventListener('wheel', onWheel, { passive: false });

    map.on('zoomend', () => {
      setZoom(map.getZoom());
    });

    map.on('click', () => {
      setHoveredTankId(null);
      onSelectTankRef.current?.(null);
    });

    const group = L.layerGroup().addTo(map);
    mapRef.current = map;
    layerGroupRef.current = group;

    return () => {
      container.removeEventListener('wheel', onWheel);
      if (wheelHintTimerRef.current) {
        clearTimeout(wheelHintTimerRef.current);
        wheelHintTimerRef.current = null;
      }
      map.remove();
      mapRef.current = null;
      layerGroupRef.current = null;
      fittedRef.current = false;
    };
  }, []);

  useEffect(() => {
    const map = mapRef.current;
    if (!map || fittedRef.current || !tanks || tanks.length === 0) {
      return;
    }
    const bounds = L.latLngBounds(tanks.map((t) => [t.latitude, t.longitude] as [number, number]));
    map.fitBounds(bounds, { padding: [52, 52], maxZoom: 14 });
    setZoom(map.getZoom());
    fittedRef.current = true;
  }, [tanks]);

  useEffect(() => {
    const group = layerGroupRef.current;
    if (!group) {
      return;
    }
    group.clearLayers();

    const haloColor = readTokenColor('--surface-card');
    const brandColor = readTokenColor('--brand-primary');
    const cutsByZone = new Map<string, ScheduledCut>();
    for (const cut of cuts ?? []) {
      if (cut.status === 'ACTIVE' || cut.status === 'SCHEDULED') {
        cutsByZone.set(cut.zoneId, cut);
      }
    }

    const hasActiveFocus =
      activeTankId !== null || (focusedZoneId !== null && focusedZoneId !== undefined);

    for (const zone of zones) {
      const ring = parseZoneRing(zone.polygonGeoJson);
      if (!ring) {
        continue;
      }
      const isFocusedZone = focusedZoneId !== null && focusedZoneId === zone.id;
      const isCovered = activeTankId !== null && zone.tankId === activeTankId;
      const isHighlighted = isCovered || isFocusedZone;
      const matchingCut = cutsByZone.get(zone.id);
      const isAffectedCut =
        zone.status === 'SCHEDULED_CUT' ||
        zone.status === 'OUT_OF_SERVICE' ||
        matchingCut !== undefined;
      const statusColor = readTokenColor(STATUS_TOKEN[zone.status]);
      const accentColor = isAffectedCut ? statusColor : brandColor;
      const label = messages.status[zone.status];
      const cutDetails = matchingCut
        ? `<br/>Motivo: ${escapeHtml(matchingCut.reason)}<br/>Horario: ${escapeHtml(formatCutWindow(matchingCut.startsAt, matchingCut.endsAt))}`
        : '';
      const popupHtml = `<strong>${escapeHtml(zone.name)}</strong><br/>Estado: ${escapeHtml(label)}<br/>Alertas activas: ${zone.activeAlertsCount}${cutDetails}<br/>${escapeHtml(messages.portal.mapReferenceNote)}`;

      if (isHighlighted) {
        L.polygon(ring, {
          stroke: true,
          color: haloColor,
          weight: 6,
          opacity: 0.92,
          lineJoin: 'round',
          fill: false,
          interactive: false
        }).addTo(group);

        L.polygon(ring, {
          stroke: true,
          color: accentColor,
          weight: 2.2,
          opacity: 0.95,
          dashArray: zone.status === 'SCHEDULED_CUT' ? '7 5' : undefined,
          lineJoin: 'round',
          fillColor: accentColor,
          fillOpacity: 0.28
        })
          .bindTooltip(`${escapeHtml(zone.name)} · ${escapeHtml(label)}`, { sticky: true })
          .bindPopup(popupHtml)
          .addTo(group);

        const zoneLines = streets?.[zone.code];
        if (zoneLines && zoneLines.length > 0) {
          L.polyline(zoneLines, {
            color: accentColor,
            weight: 1.15,
            opacity: 0.34,
            lineCap: 'round',
            lineJoin: 'round',
            interactive: false
          }).addTo(group);
        }

        if (zoom >= STREET_LABEL_MIN_ZOOM && labels?.[zone.code]) {
          for (const streetLabel of labels[zone.code]) {
            L.marker([streetLabel.lat, streetLabel.lng], {
              icon: createStreetPillIcon(streetLabel.text),
              interactive: false,
              zIndexOffset: 200
            }).addTo(group);
          }
        }
      } else {
        L.polygon(ring, {
          stroke: true,
          color: accentColor,
          weight: hasActiveFocus ? 1 : isAffectedCut ? 1.8 : 1.3,
          opacity: hasActiveFocus ? 0.24 : isAffectedCut ? 0.85 : 0.56,
          dashArray:
            zone.status === 'SCHEDULED_CUT' ? '6 4' : hasActiveFocus ? undefined : '3 3',
          lineJoin: 'round',
          fillColor: accentColor,
          fillOpacity: hasActiveFocus ? 0.03 : isAffectedCut ? 0.16 : 0.08
        })
          .bindTooltip(`${escapeHtml(zone.name)} · ${escapeHtml(label)}`, { sticky: true })
          .bindPopup(popupHtml)
          .addTo(group);
      }
    }

    if (tanks && tanks.length > 0) {
      const hoverEnabled = supportsHover();
      for (const tank of tanks) {
        const isActive = activeTankId === tank.id;
        const isDimmed = activeTankId !== null && !isActive;
        const coveredZones = zones.filter((z) => z.tankId === tank.id);
        const zoneStatus = deriveTankZoneStatus(coveredZones);
        const zoneNames =
          coveredZones.length > 0
            ? coveredZones.map((z) => escapeHtml(z.name)).join(', ')
            : 'Sin sectores vinculados';

        const marker = L.marker([tank.latitude, tank.longitude], {
          icon: createTankDivIcon(tank, zoneStatus, isActive, isDimmed, zoom),
          zIndexOffset: isActive ? 500 : 120,
          alt: tank.name,
          title: tank.name
        });

        const confidenceLabel =
          tank.dataConfidence === 'VERIFIED'
            ? messages.operator.confidenceVerified
            : messages.operator.confidenceEstimated;

        if (isOperationalTank(tank)) {
          const etaText =
            tank.etaMinutes === null
              ? messages.operator.infiniteEta
              : `${tank.etaMinutes} ${messages.operator.etaUnit}`;
          marker.bindTooltip(
            `${escapeHtml(tank.name)} · ${tank.levelPct}% (${coveredZones.length} ${coveredZones.length === 1 ? 'sector' : 'sectores'})`,
            { direction: 'top', offset: [0, -6] }
          );
          marker.bindPopup(
            `<strong>${escapeHtml(tank.name)}</strong><br/>Nivel: ${tank.levelPct}%<br/>Autonomía: ${escapeHtml(etaText)}<br/>Cobertura: ${zoneNames}<br/>Ubicación: ${escapeHtml(confidenceLabel)}`
          );
        } else {
          marker.bindTooltip(
            `${escapeHtml(tank.name)} · ${escapeHtml(messages.status[zoneStatus])}`,
            { direction: 'top', offset: [0, -6] }
          );
          marker.bindPopup(
            `<strong>${escapeHtml(tank.name)}</strong><br/>Estado del sector: ${escapeHtml(messages.status[zoneStatus])}<br/>Cobertura: ${zoneNames}<br/>Ubicación: ${escapeHtml(confidenceLabel)}`
          );
        }

        if (hoverEnabled) {
          marker.on('mouseover', () => {
            setHoveredTankId(tank.id);
          });
          marker.on('mouseout', () => {
            setHoveredTankId((current) => (current === tank.id ? null : current));
          });
        }

        marker.on('click', (event) => {
          L.DomEvent.stopPropagation(event);
          onSelectTankRef.current?.(selectedTankId === tank.id ? null : tank.id);
        });
        marker.addTo(group);
      }
    }
  }, [zones, tanks, cuts, streets, labels, zoom, activeTankId, selectedTankId, focusedZoneId]);

  const activeTank = activeTankId
    ? (tanks?.find((t) => t.id === activeTankId) ?? null)
    : null;
  const showFloatingAssetName =
    activeTank !== null && !isOperationalTank(activeTank) && !supportsHover();

  return (
    <div className="map-shell">
      <div
        ref={containerRef}
        className={heightClass ?? 'map-container'}
        role="region"
        aria-label={messages.portal.mapTitle}
      />
      {showFloatingAssetName && activeTank && (
        <div className="map-active-label" role="status" aria-live="polite">
          {activeTank.name}
        </div>
      )}
      <div
        className={`map-wheel-hint${showWheelHint ? ' is-visible' : ''}`}
        aria-hidden="true"
      >
        {wheelZoomHintText()}
      </div>
      {tileState !== 'ready' && (
        <div
          className={`map-tile-status${tileState === 'error' ? ' is-error' : ''}`}
          role={tileState === 'error' ? 'alert' : 'status'}
        >
          {tileState === 'error' ? messages.portal.mapTilesUnavailable : messages.portal.mapLoading}
        </div>
      )}
    </div>
  );
}
