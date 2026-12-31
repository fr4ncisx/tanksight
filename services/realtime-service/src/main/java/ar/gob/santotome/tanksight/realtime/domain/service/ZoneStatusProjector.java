package ar.gob.santotome.tanksight.realtime.domain.service;

import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.AlertSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicAlertSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicOverviewView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicTankView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicZoneView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.ScheduledCutSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.TankSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.ZoneSnapshot;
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
                  int count =
                      (int) activeAlerts.stream().filter(a -> z.id().equals(a.zoneId())).count();
                  return new PublicZoneView(
                      z.id(), z.code(), z.name(), z.tankId(), z.polygonGeoJson(), status, count, now);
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

    double totalInM3h = round2(tanks.stream().mapToDouble(TankSnapshot::inflowM3h).sum());
    double totalOutM3h = round2(tanks.stream().mapToDouble(TankSnapshot::outflowM3h).sum());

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
                        t.dataConfidence(),
                        round2(t.inflowM3h()),
                        round2(t.outflowM3h())))
            .toList();

    return new PublicOverviewView(
        now,
        publicZones.size(),
        normal,
        atRisk,
        outOfService,
        scheduledCut,
        publicAlerts.size(),
        totalInM3h,
        totalOutM3h,
        round2(totalInM3h / 3.6),
        round2(totalOutM3h / 3.6),
        publicZones,
        publicTanks,
        publicAlerts,
        activeCuts);
  }

  private static boolean isActive(String status) {
    return "OPEN".equalsIgnoreCase(status) || "ACKNOWLEDGED".equalsIgnoreCase(status);
  }

  private static double round2(double value) {
    return Math.round(value * 100.0) / 100.0;
  }
}
