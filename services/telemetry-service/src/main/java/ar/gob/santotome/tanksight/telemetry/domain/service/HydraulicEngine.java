package ar.gob.santotome.tanksight.telemetry.domain.service;

import ar.gob.santotome.tanksight.telemetry.domain.exception.TelemetryDomainException;
import ar.gob.santotome.tanksight.telemetry.domain.model.TankSpec;
import ar.gob.santotome.tanksight.telemetry.domain.model.TelemetryReading;
import java.time.Instant;
import java.util.UUID;

public final class HydraulicEngine {

  private static final double M3H_TO_LS_DIVISOR = 3.6;

  private HydraulicEngine() {}

  public static TelemetryReading compute(
      TankSpec tank,
      Instant sampledAt,
      double inflowM3h,
      double outflowM3h,
      double levelMeters,
      String source,
      Instant now) {
    if (tank == null || !tank.active()) {
      throw new TelemetryDomainException("TANK_INACTIVE_OR_MISSING", "Tank is not active", 422);
    }
    if (sampledAt == null) {
      throw new TelemetryDomainException("INVALID_SAMPLE", "sampledAt is required", 400);
    }
    if (!Double.isFinite(inflowM3h) || inflowM3h < 0.0) {
      throw new TelemetryDomainException("INVALID_SAMPLE", "inflowM3h must be non-negative", 400);
    }
    if (!Double.isFinite(outflowM3h) || outflowM3h < 0.0) {
      throw new TelemetryDomainException("INVALID_SAMPLE", "outflowM3h must be non-negative", 400);
    }
    if (!Double.isFinite(levelMeters)
        || levelMeters < 0.0
        || levelMeters > tank.maxHeightMeters() + 1e-6) {
      throw new TelemetryDomainException(
          "INVALID_SAMPLE", "levelMeters must be between 0 and maxHeightMeters", 400);
    }

    double clampedLevel = Math.min(levelMeters, tank.maxHeightMeters());
    double rawVolume =
        switch (tank.geometryType()) {
          case CYLINDRICAL -> {
            if (tank.radiusMeters() == null || tank.radiusMeters() <= 0.0) {
              throw new TelemetryDomainException(
                  "INVALID_TANK_SPEC", "Cylindrical tank missing radiusMeters", 422);
            }
            yield Math.PI * tank.radiusMeters() * tank.radiusMeters() * clampedLevel;
          }
          case PRISMATIC -> {
            if (tank.baseAreaM2() == null || tank.baseAreaM2() <= 0.0) {
              throw new TelemetryDomainException(
                  "INVALID_TANK_SPEC", "Prismatic tank missing baseAreaM2", 422);
            }
            yield tank.baseAreaM2() * clampedLevel;
          }
        };

    double maxCapacity = round2(tank.maxCapacityM3());
    double volumeM3 = Math.min(round2(rawVolume), maxCapacity);
    double levelPct =
        Math.min(100.0, Math.max(0.0, round2((clampedLevel / tank.maxHeightMeters()) * 100.0)));
    double inflowLs = round2(inflowM3h / M3H_TO_LS_DIVISOR);
    double outflowLs = round2(outflowM3h / M3H_TO_LS_DIVISOR);
    double netFlowM3h = round2(inflowM3h - outflowM3h);

    Double etaMinutes = null;
    if (outflowM3h > inflowM3h) {
      if (volumeM3 <= 0.0) {
        etaMinutes = 0.0;
      } else {
        etaMinutes = round2((volumeM3 / (outflowM3h - inflowM3h)) * 60.0);
      }
    }

    String cleanSource = (source == null || source.isBlank()) ? "simulator" : source.trim();
    return new TelemetryReading(
        UUID.randomUUID(),
        tank.id(),
        tank.code(),
        sampledAt,
        round2(inflowM3h),
        round2(outflowM3h),
        inflowLs,
        outflowLs,
        round2(clampedLevel),
        levelPct,
        volumeM3,
        maxCapacity,
        etaMinutes,
        netFlowM3h,
        cleanSource,
        now);
  }

  public static double round2(double value) {
    return Math.round(value * 100.0) / 100.0;
  }
}
