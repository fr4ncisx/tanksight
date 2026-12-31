package ar.gob.santotome.tanksight.network.domain.model;

import java.time.Instant;
import java.util.UUID;

public record NetworkOutboxRecord(
    UUID id,
    String topic,
    String eventKey,
    String eventType,
    String correlationId,
    String payloadJson,
    Instant createdAt,
    Instant publishedAt) {}
