package ar.gob.santotome.tanksight.telemetry.domain.model;

import java.time.Instant;
import java.util.UUID;

public record TelemetryOutboxRecord(
    UUID id,
    String topic,
    String eventKey,
    String eventType,
    String correlationId,
    String payloadJson,
    Instant createdAt,
    Instant publishedAt) {}
