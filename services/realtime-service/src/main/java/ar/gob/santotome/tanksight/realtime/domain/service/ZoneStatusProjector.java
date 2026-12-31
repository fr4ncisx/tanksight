package ar.gob.santotome.tanksight.realtime.domain.service;

import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.AlertSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicAlertSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicOverviewView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicTankView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicZoneView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.ScheduledCutSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.TankSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.ZoneSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.ServiceCondition;
import ar.gob.santotome.tanksight.realtime.domain.model.ServiceStatus;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public final class ZoneStatusProjector {

  private ZoneStatusProjector() {}

  public static ServiceStatus deriveZoneStatus(
      UUID zoneId,
      List<AlertSnapshot> activeAlerts,
      List<ScheduledCutSnapshot> activeCuts,
      Instant now) {
    boolean hasActiveCut =
        activeCuts.stream()
            .anyMatch(
                cut ->
                    zoneId.equals(cut.zoneId())
                        && !"CANCELLED".equalsIgnoreCase(cut.status())
                        && !now.isBefore(cut.startsAt())
                        && !now.isAfter(cut.endsAt()));
    if (hasActiveCut) {
      return ServiceStatus.SCHEDULED_CUT;
    }

    boolean outOfService =
        activeAlerts.stream()
            .anyMatch(
                a ->
                    zoneId.equals(a.zoneId())
                        && isActive(a.status())
                        && "OUT_OF_SERVICE".equalsIgnoreCase(a.derivedZoneStatus()));
    if (outOfService) {
      return ServiceStatus.OUT_OF_SERVICE;
    }

    boolean atRisk =
        activeAlerts.stream()
            .anyMatch(
                a ->
                    zoneId.equals(a.zoneId())
                        && isActive(a.status())
                        && "AT_RISK".equalsIgnoreCase(a.derivedZoneStatus()));
    if (atRisk) {
      return ServiceStatus.AT_RISK;
    }

    return ServiceStatus.NORMAL;
  }

  public static ServiceCondition deriveServiceCondition(
      UUID zoneId, ServiceStatus status, List<AlertSnapshot> activeAlerts) {
    if (status == ServiceStatus.SCHEDULED_CUT) {
      return ServiceCondition.SCHEDULED_CUT;
    }
    if (status == ServiceStatus.NORMAL) {
      return ServiceCondition.NORMAL_PRESSURE;
    }
    List<AlertSnapshot> zoneAlerts =
        activeAlerts.stream()
            .filter(a -> zoneId.equals(a.zoneId()) && isActive(a.status()))
            .toList();
    boolean hasExternalFault =
        zoneAlerts.stream().anyMatch(a -> "LOW_INFLOW".equalsIgnoreCase(a.ruleType()));
    if (hasExternalFault) {
      return ServiceCondition.EXTERNAL_FAULT;
    }
    if (status == ServiceStatus.OUT_OF_SERVICE) {
      return ServiceCondition.SUPPLY_OUTAGE;
    }
    boolean hasLowPressure =
        zoneAlerts.stream().anyMatch(a -> isLowPressureRule(a.ruleType()));
    return hasLowPressure ? ServiceCondition.LOW_PRESSURE : ServiceCondition.OTHER_FAULT;
  }

  public static ServiceCondition deriveAlertCondition(AlertSnapshot alert) {
    if (!isActive(alert.status())) {
      return ServiceCondition.NORMAL_PRESSURE;
    }
    if ("LOW_INFLOW".equalsIgnoreCase(alert.ruleType())) {
      return ServiceCondition.EXTERNAL_FAULT;
    }
    if ("OUT_OF_SERVICE".equalsIgnoreCase(alert.derivedZoneStatus())) {
      return ServiceCondition.SUPPLY_OUTAGE;
    }
    if (isLowPressureRule(alert.ruleType())) {
      return ServiceCondition.LOW_PRESSURE;
    }
    return ServiceCondition.OTHER_FAULT;
  }

  public static ServiceCondition deriveOverallCondition(
      List<PublicZoneView> publicZones, List<AlertSnapshot> activeAlerts) {
    boolean hasExternalFault =
        activeAlerts.stream()
            .anyMatch(a -> isActive(a.status()) && "LOW_INFLOW".equalsIgnoreCase(a.ruleType()));
    if (hasExternalFault) {
      return ServiceCondition.EXTERNAL_FAULT;
    }
    if (publicZones.stream().anyMatch(z -> z.serviceCondition() == ServiceCondition.SUPPLY_OUTAGE)) {
      return ServiceCondition.SUPPLY_OUTAGE;
    }
    if (publicZones.stream().anyMatch(z -> z.serviceCondition() == ServiceCondition.SCHEDULED_CUT)) {
      return ServiceCondition.SCHEDULED_CUT;
    }
    if (publicZones.stream().anyMatch(z -> z.serviceCondition() == ServiceCondition.LOW_PRESSURE)) {
      return ServiceCondition.LOW_PRESSURE;
    }
    if (publicZones.stream().anyMatch(z -> z.serviceCondition() == ServiceCondition.OTHER_FAULT)) {
      return ServiceCondition.OTHER_FAULT;
    }
    return ServiceCondition.NORMAL_PRESSURE;
  }

  public static PublicOverviewView buildPublicOverview(
      List<ZoneSnapshot> zones,
      List<TankSnapshot> tanks,
      List<AlertSnapshot> alerts,
      List<ScheduledCutSnapshot> cuts,
      Instant now) {
    List<AlertSnapshot> activeAlerts =
        alerts.stream().filter(a -> isActive(a.status())).toList();

    List<PublicZoneView> publicZones =
        zones.stream()
            .map(
                z -> {
                  ServiceStatus status = deriveZoneStatus(z.id(), activeAlerts, cuts, now);
                  ServiceCondition condition =
                      deriveServiceCondition(z.id(), status, activeAlerts);
                  int count =
                      (int) activeAlerts.stream().filter(a -> z.id().equals(a.zoneId())).count();
                  return new PublicZoneView(
                      z.id(),
                      z.code(),
                      z.name(),
                      z.tankId(),
                      z.polygonGeoJson(),
                      status,
                      condition,
                      count,
                      now);
                })
            .toList();

    int normal = 0;
    int atRisk = 0;
    int outOfService = 0;
    int scheduledCut = 0;
    for (PublicZoneView z : publicZones) {
      switch (z.status()) {
        case NORMAL -> normal++;
        case AT_RISK -> atRisk++;
        case OUT_OF_SERVICE -> outOfService++;
        case SCHEDULED_CUT -> scheduledCut++;
      }
    }

    List<PublicAlertSnapshot> publicAlerts =
        activeAlerts.stream()
            .map(
                a ->
                    new PublicAlertSnapshot(
                        a.id(),
                        a.zoneId(),
                        a.zoneCode(),
                        a.zoneName(),
                        a.severity(),
                        a.status(),
                        a.derivedZoneStatus(),
                        deriveAlertCondition(a),
                        a.publicMessage(),
                        a.openedAt(),
                        a.resolvedAt()))
            .toList();

    List<ScheduledCutSnapshot> activeCuts =
        cuts.stream()
            .filter(
                c ->
                    !"CANCELLED".equalsIgnoreCase(c.status())
                        && !now.isBefore(c.startsAt())
                        && !now.isAfter(c.endsAt()))
            .toList();

    List<PublicTankView> publicTanks =
        tanks.stream()
            .sorted(Comparator.comparing(TankSnapshot::code))
            .map(
                t ->
                    new PublicTankView(
                        t.id(),
                        t.code(),
                        t.name(),
                        t.latitude(),
                        t.longitude(),
                        t.dataConfidence()))
            .toList();

    ServiceCondition overallCondition = deriveOverallCondition(publicZones, activeAlerts);

    return new PublicOverviewView(
        now,
        overallCondition,
        publicZones.size(),
        normal,
        atRisk,
        outOfService,
        scheduledCut,
        publicAlerts.size(),
        publicZones,
        publicTanks,
        publicAlerts,
        activeCuts);
  }

  private static boolean isLowPressureRule(String ruleType) {
    return "LOW_OUTFLOW".equalsIgnoreCase(ruleType)
        || "LOW_LEVEL".equalsIgnoreCase(ruleType)
        || "COMPLAINT_CLUSTER".equalsIgnoreCase(ruleType);
  }

  private static boolean isActive(String status) {
    return "OPEN".equalsIgnoreCase(status) || "ACKNOWLEDGED".equalsIgnoreCase(status);
  }
}
