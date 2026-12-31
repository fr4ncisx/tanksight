package ar.gob.santotome.tanksight.simulator.domain.model;

import java.util.UUID;

public record SimulatedTankConfig(
    UUID id,
    String code,
    double maxHeightMeters,
    double maxCapacityM3,
    double baselineInflowM3h,
    double baselineOutflowM3h,
    boolean active) {}
