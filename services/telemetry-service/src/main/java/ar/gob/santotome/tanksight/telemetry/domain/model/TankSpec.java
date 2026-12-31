package ar.gob.santotome.tanksight.telemetry.domain.model;

import java.util.UUID;

public record TankSpec(
    UUID id,
    String code,
    TankGeometryType geometryType,
    Double radiusMeters,
    Double baseAreaM2,
    double maxHeightMeters,
    double maxCapacityM3,
    double baselineInflowM3h,
    double baselineOutflowM3h,
    boolean active) {}
