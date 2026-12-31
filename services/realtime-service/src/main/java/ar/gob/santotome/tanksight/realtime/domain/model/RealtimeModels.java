package ar.gob.santotome.tanksight.realtime.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class RealtimeModels {

  private RealtimeModels() {}

  public record TankSnapshot(
      UUID id,
      String code,
      String name,
      double latitude,
      double longitude,
      double maxHeightMeters,
      double maxCapacityM3,
      double inflowM3h,
      double outflowM3h,
      double inflowLs,
      double outflowLs,
      double levelMeters,
      double levelPct,
      double volumeM3,
      Double etaMinutes,
      double netFlowM3h,
      String dataConfidence,
      Instant sampledAt) {}

  public record ZoneSnapshot(
      UUID id,
      String code,
      String name,
      UUID tankId,
      String polygonGeoJson,
      ServiceStatus status,
      int activeAlertsCount,
      Instant updatedAt) {}

  public record PublicTankView(
      UUID id,
      String code,
      String name,
      double latitude,
      double longitude,
      String dataConfidence,
      double inflowM3h,
      double outflowM3h) {}

  public record PublicZoneView(
      UUID id,
      String code,
      String name,
      UUID tankId,
      String polygonGeoJson,
      ServiceStatus status,
      int activeAlertsCount,
      Instant updatedAt) {}

  public record AlertSnapshot(
      UUID id,
      String scopeType,
      UUID scopeId,
      String tankCode,
      UUID zoneId,
      String zoneCode,
      String zoneName,
      String ruleType,
      String severity,
      String status,
      String derivedZoneStatus,
      double observedValue,
      double thresholdValue,
      String message,
      String publicMessage,
      Instant openedAt,
      Instant resolvedAt) {}

  public record PublicAlertSnapshot(
      UUID id,
      UUID zoneId,
      String zoneCode,
      String zoneName,
      String severity,
      String status,
      String derivedZoneStatus,
      String publicMessage,
      Instant openedAt,
      Instant resolvedAt) {}

  public record ScheduledCutSnapshot(
      UUID id,
      UUID zoneId,
      String zoneCode,
      String zoneName,
      Instant startsAt,
      Instant endsAt,
      String reason,
      String status) {}

  public record PublicOverviewView(
      Instant updatedAt,
      int totalZones,
      int normalZones,
      int atRiskZones,
      int outOfServiceZones,
      int scheduledCutZones,
      int activeAlertsCount,
      double totalInflowM3h,
      double totalOutflowM3h,
      double totalInflowLs,
      double totalOutflowLs,
      List<PublicZoneView> zones,
      List<PublicTankView> tanks,
      List<PublicAlertSnapshot> activeAlerts,
      List<ScheduledCutSnapshot> activeCuts) {}

  public record OperatorDashboardView(
      Instant updatedAt,
      PublicOverviewView summary,
      List<TankSnapshot> tanks,
      List<AlertSnapshot> alerts,
      List<ZoneSnapshot> zones,
      List<ScheduledCutSnapshot> activeCuts) {}

  public record StreamEnvelope(String eventType, String id, Instant occurredAt, Object data) {}
}
