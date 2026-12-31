package ar.gob.santotome.tanksight.network.infrastructure.in.rest;

import ar.gob.santotome.tanksight.network.domain.model.AlertRuleType;
import ar.gob.santotome.tanksight.network.domain.model.AlertSeverity;
import ar.gob.santotome.tanksight.network.domain.model.DataConfidence;
import ar.gob.santotome.tanksight.network.domain.model.ScheduledCutStatus;
import ar.gob.santotome.tanksight.network.domain.model.SupplySourceType;
import ar.gob.santotome.tanksight.network.domain.model.TankGeometryType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class NetworkDtos {

  private NetworkDtos() {}

  public record CreateSupplySourceRequest(
      @NotBlank @Size(min = 2, max = 64) String code,
      @NotBlank @Size(min = 3, max = 160) String name,
      @NotNull SupplySourceType sourceType,
      @NotNull @DecimalMin("0.01") Double nominalInflowM3h,
      DataConfidence dataConfidence,
      Boolean active) {}

  public record UpdateSupplySourceRequest(
      @Size(min = 3, max = 160) String name,
      SupplySourceType sourceType,
      @DecimalMin("0.01") Double nominalInflowM3h,
      DataConfidence dataConfidence,
      Boolean active) {}

  public record CreateTankRequest(
      @NotBlank @Size(min = 2, max = 64) String code,
      @NotBlank @Size(min = 3, max = 160) String name,
      @NotNull TankGeometryType geometryType,
      Double radiusMeters,
      Double baseAreaM2,
      @NotNull @DecimalMin("0.01") Double maxHeightMeters,
      @NotNull Double latitude,
      @NotNull Double longitude,
      @NotNull @DecimalMin("0.0") Double baselineInflowM3h,
      @NotNull @DecimalMin("0.0") Double baselineOutflowM3h,
      @NotNull UUID supplySourceId,
      UUID upstreamTankId,
      DataConfidence dataConfidence,
      Boolean active) {}

  public record UpdateTankRequest(
      @Size(min = 3, max = 160) String name,
      TankGeometryType geometryType,
      Double radiusMeters,
      Double baseAreaM2,
      @DecimalMin("0.01") Double maxHeightMeters,
      Double latitude,
      Double longitude,
      @DecimalMin("0.0") Double baselineInflowM3h,
      @DecimalMin("0.0") Double baselineOutflowM3h,
      UUID supplySourceId,
      UUID upstreamTankId,
      Boolean clearUpstreamTank,
      DataConfidence dataConfidence,
      Boolean active) {}

  public record CreateZoneRequest(
      @NotBlank @Size(min = 2, max = 64) String code,
      @NotBlank @Size(min = 3, max = 160) String name,
      @NotNull UUID tankId,
      @NotBlank String polygonGeoJson,
      Boolean active) {}

  public record UpdateZoneRequest(
      @Size(min = 3, max = 160) String name,
      UUID tankId,
      String polygonGeoJson,
      Boolean active) {}

  public record CreateAlertRuleRequest(
      @NotNull AlertRuleType ruleType,
      UUID tankId,
      @NotNull Double thresholdValue,
      Integer windowMinutes,
      @NotNull @Min(1) Integer confirmationReadings,
      AlertSeverity severity,
      Boolean enabled) {}

  public record UpdateAlertRuleRequest(
      Double thresholdValue,
      Integer windowMinutes,
      @Min(1) Integer confirmationReadings,
      AlertSeverity severity,
      Boolean enabled) {}

  public record CreateScheduledCutRequest(
      @NotNull UUID zoneId,
      @NotNull Instant startsAt,
      @NotNull Instant endsAt,
      @NotBlank @Size(min = 3, max = 500) String reason) {}

  public record UpdateScheduledCutRequest(
      Instant startsAt,
      Instant endsAt,
      @Size(min = 3, max = 500) String reason,
      ScheduledCutStatus status) {}
}
