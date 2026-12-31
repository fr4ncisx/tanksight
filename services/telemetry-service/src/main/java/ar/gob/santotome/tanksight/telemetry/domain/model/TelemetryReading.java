package ar.gob.santotome.tanksight.telemetry.domain.model;

import java.time.Instant;
import java.util.UUID;

public record TelemetryReading(
    UUID readingId,
    UUID tankId,
    String tankCode,
    Instant sampledAt,
    double inflowM3h,
    double outflowM3h,
    double inflowLs,
    double outflowLs,
    double levelMeters,
    double levelPct,
    double volumeM3,
    double maxCapacityM3,
    Double etaMinutes,
    double netFlowM3h,
    String source,
    Instant createdAt) {}
