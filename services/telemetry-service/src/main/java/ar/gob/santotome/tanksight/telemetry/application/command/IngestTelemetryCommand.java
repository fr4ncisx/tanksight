package ar.gob.santotome.tanksight.telemetry.application.command;

import java.time.Instant;
import java.util.UUID;

public record IngestTelemetryCommand(
    UUID tankId,
    Instant sampledAt,
    double inflowM3h,
    double outflowM3h,
    double levelMeters,
    String source,
    String correlationId) {}
