package ar.gob.santotome.tanksight.network.domain.service;

import ar.gob.santotome.tanksight.network.domain.exception.NetworkDomainException;
import ar.gob.santotome.tanksight.network.domain.model.AlertRuleType;
import ar.gob.santotome.tanksight.network.domain.model.TankGeometryType;
import java.time.Instant;
import java.util.UUID;

public final class NetworkDomainValidator {

  private NetworkDomainValidator() {}

  public static String normalizeCode(String rawCode) {
    if (rawCode == null || rawCode.isBlank()) {
      throw new NetworkDomainException("INVALID_CODE", "Code must not be blank", 400);
    }
    return rawCode.trim().toUpperCase();
  }

  public static double computeAndValidateCapacityM3(
      TankGeometryType geometryType,
      Double radiusMeters,
      Double baseAreaM2,
      double maxHeightMeters) {
    if (geometryType == null) {
      throw new NetworkDomainException(
          "INVALID_TANK_GEOMETRY", "Geometry type is required", 400);
    }
    if (maxHeightMeters <= 0.0 || !Double.isFinite(maxHeightMeters)) {
      throw new NetworkDomainException(
          "INVALID_TANK_GEOMETRY", "Max height must be positive", 400);
    }
    double capacity =
        switch (geometryType) {
          case CYLINDRICAL -> {
            if (radiusMeters == null || radiusMeters <= 0.0 || !Double.isFinite(radiusMeters)) {
              throw new NetworkDomainException(
                  "INVALID_TANK_GEOMETRY", "Cylindrical tank requires positive radiusMeters", 400);
            }
            if (baseAreaM2 != null) {
              throw new NetworkDomainException(
                  "INVALID_TANK_GEOMETRY", "Cylindrical tank must not define baseAreaM2", 400);
            }
            yield Math.PI * radiusMeters * radiusMeters * maxHeightMeters;
          }
          case PRISMATIC -> {
            if (baseAreaM2 == null || baseAreaM2 <= 0.0 || !Double.isFinite(baseAreaM2)) {
              throw new NetworkDomainException(
                  "INVALID_TANK_GEOMETRY", "Prismatic tank requires positive baseAreaM2", 400);
            }
            if (radiusMeters != null) {
              throw new NetworkDomainException(
                  "INVALID_TANK_GEOMETRY", "Prismatic tank must not define radiusMeters", 400);
            }
            yield baseAreaM2 * maxHeightMeters;
          }
        };
    return Math.round(capacity * 100.0) / 100.0;
  }

  public static void validateCoordinates(double latitude, double longitude) {
    if (!Double.isFinite(latitude) || latitude < -90.0 || latitude > 90.0) {
      throw new NetworkDomainException(
          "INVALID_COORDINATES", "Latitude must be between -90 and 90", 400);
    }
    if (!Double.isFinite(longitude) || longitude < -180.0 || longitude > 180.0) {
      throw new NetworkDomainException(
          "INVALID_COORDINATES", "Longitude must be between -180 and 180", 400);
    }
  }

  public static void validateBaselines(double inflowM3h, double outflowM3h) {
    if (!Double.isFinite(inflowM3h) || inflowM3h < 0.0) {
      throw new NetworkDomainException(
          "INVALID_BASELINE", "Baseline inflow must be non-negative", 400);
    }
    if (!Double.isFinite(outflowM3h) || outflowM3h < 0.0) {
      throw new NetworkDomainException(
          "INVALID_BASELINE", "Baseline outflow must be non-negative", 400);
    }
  }

  public static void validateUpstreamTank(UUID tankId, UUID upstreamTankId) {
    if (tankId != null && tankId.equals(upstreamTankId)) {
      throw new NetworkDomainException(
          "INVALID_UPSTREAM_TANK", "A tank cannot reference itself as upstream", 400);
    }
  }

  public static void validateSupplySourceInflow(double nominalInflowM3h) {
    if (!Double.isFinite(nominalInflowM3h) || nominalInflowM3h <= 0.0) {
      throw new NetworkDomainException(
          "INVALID_SUPPLY_SOURCE", "Nominal inflow must be positive", 400);
    }
  }

  public static void validatePolygonGeoJson(String geoJson) {
    if (geoJson == null
        || geoJson.isBlank()
        || !geoJson.contains("\"Polygon\"")
        || !geoJson.contains("\"coordinates\"")) {
      throw new NetworkDomainException(
          "INVALID_ZONE_POLYGON", "Zone geometry must be a valid GeoJSON Polygon", 400);
    }
  }

  public static void validateAlertRule(
      AlertRuleType ruleType,
      double thresholdValue,
      Integer windowMinutes,
      int confirmationReadings) {
    if (ruleType == null) {
      throw new NetworkDomainException("INVALID_ALERT_RULE", "Alert rule type is required", 400);
    }
    if (!Double.isFinite(thresholdValue) || thresholdValue <= 0.0) {
      throw new NetworkDomainException(
          "INVALID_ALERT_RULE", "Threshold value must be positive", 400);
    }
    if (confirmationReadings < 1) {
      throw new NetworkDomainException(
          "INVALID_ALERT_RULE", "Confirmation readings must be at least 1", 400);
    }
    switch (ruleType) {
      case CRITICAL_LEVEL, LOW_INFLOW, LOW_OUTFLOW -> {
        if (thresholdValue > 100.0) {
          throw new NetworkDomainException(
              "INVALID_ALERT_RULE", "Percentage threshold must not exceed 100", 400);
        }
      }
      case LOW_ETA -> {
      }
      case COMPLAINT_CLUSTER -> {
        if (thresholdValue < 1.0) {
          throw new NetworkDomainException(
              "INVALID_ALERT_RULE", "Complaint cluster threshold must be at least 1", 400);
        }
        if (windowMinutes == null || windowMinutes < 1) {
          throw new NetworkDomainException(
              "INVALID_ALERT_RULE", "Complaint cluster rule requires positive windowMinutes", 400);
        }
      }
    }
  }

  public static void validateScheduledCutWindow(Instant startsAt, Instant endsAt, String reason) {
    if (startsAt == null || endsAt == null || !endsAt.isAfter(startsAt)) {
      throw new NetworkDomainException(
          "INVALID_CUT_WINDOW", "Scheduled cut end time must be after start time", 400);
    }
    if (reason == null || reason.isBlank()) {
      throw new NetworkDomainException(
          "INVALID_CUT_REASON", "Scheduled cut reason must not be blank", 400);
    }
  }
}
