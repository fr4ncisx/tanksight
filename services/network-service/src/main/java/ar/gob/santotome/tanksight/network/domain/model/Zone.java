package ar.gob.santotome.tanksight.network.domain.model;

import java.time.Instant;
import java.util.UUID;

public record Zone(
    UUID id,
    String code,
    String name,
    UUID tankId,
    String polygonGeoJson,
    boolean active,
    Instant createdAt,
    Instant updatedAt) {}
