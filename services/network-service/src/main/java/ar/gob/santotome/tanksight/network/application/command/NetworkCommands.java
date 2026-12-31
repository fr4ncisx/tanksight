package ar.gob.santotome.tanksight.network.application.command;

import ar.gob.santotome.tanksight.network.domain.model.AlertRuleType;
import ar.gob.santotome.tanksight.network.domain.model.AlertSeverity;
import ar.gob.santotome.tanksight.network.domain.model.DataConfidence;
import ar.gob.santotome.tanksight.network.domain.model.ScheduledCutStatus;
import ar.gob.santotome.tanksight.network.domain.model.SupplySourceType;
import ar.gob.santotome.tanksight.network.domain.model.TankGeometryType;
import java.time.Instant;
import java.util.UUID;

public final class NetworkCommands {

  private NetworkCommands() {}

  public record CreateSupplySourceCommand(
      String code,
      String name,
      SupplySourceType sourceType,
      double nominalInflowM3h,
      DataConfidence dataConfidence,
      boolean active,
      String correlationId) {}

  public record UpdateSupplySourceCommand(
      UUID id,
      String name,
      SupplySourceType sourceType,
      Double nominalInflowM3h,
      DataConfidence dataConfidence,
      Boolean active,
      String correlationId) {}

  public record CreateTankCommand(
      String code,
      String name,
      TankGeometryType geometryType,
      Double radiusMeters,
      Double baseAreaM2,
      double maxHeightMeters,
      double latitude,
      double longitude,
      double baselineInflowM3h,
      double baselineOutflowM3h,
      UUID supplySourceId,
      UUID upstreamTankId,
      DataConfidence dataConfidence,
      boolean active,
      String correlationId) {}

  public record UpdateTankCommand(
      UUID id,
      String name,
      TankGeometryType geometryType,
      Double radiusMeters,
      Double baseAreaM2,
      Double maxHeightMeters,
      Double latitude,
      Double longitude,
      Double baselineInflowM3h,
      Double baselineOutflowM3h,
      UUID supplySourceId,
      UUID upstreamTankId,
      boolean clearUpstreamTank,
      DataConfidence dataConfidence,
      Boolean active,
      String correlationId) {}

  public record CreateZoneCommand(
      String code,
      String name,
      UUID tankId,
      String polygonGeoJson,
      boolean active,
      String correlationId) {}

  public record UpdateZoneCommand(
      UUID id,
      String name,
      UUID tankId,
      String polygonGeoJson,
      Boolean active,
      String correlationId) {}

  public record CreateAlertRuleCommand(
      AlertRuleType ruleType,
      UUID tankId,
      double thresholdValue,
      Integer windowMinutes,
      int confirmationReadings,
      AlertSeverity severity,
      boolean enabled,
      String correlationId) {}

  public record UpdateAlertRuleCommand(
      UUID id,
      Double thresholdValue,
      Integer windowMinutes,
      Integer confirmationReadings,
      AlertSeverity severity,
      Boolean enabled,
      String correlationId) {}

  public record CreateScheduledCutCommand(
      UUID zoneId, Instant startsAt, Instant endsAt, String reason, String correlationId) {}

  public record UpdateScheduledCutCommand(
      UUID id,
      Instant startsAt,
      Instant endsAt,
      String reason,
      ScheduledCutStatus status,
      String correlationId) {}
}
