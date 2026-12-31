package ar.gob.santotome.tanksight.simulator.domain.model;

import java.time.Instant;
import java.util.UUID;

public record SimulatedReading(
    UUID tankId,
    String tankCode,
    Instant sampledAt,
    double inflowM3h,
    double outflowM3h,
    double levelMeters,
    String source) {}
