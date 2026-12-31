package ar.gob.santotome.tanksight.simulator.domain.model;

import java.time.Instant;

public record SimulatorState(
    SimulationScenario scenario,
    String targetTankCode,
    long tickMs,
    long totalTicksExecuted,
    Instant lastTickAt) {}
