package ar.gob.santotome.tanksight.network.domain.model;

import java.time.Instant;
import java.util.UUID;

public record SupplySource(
    UUID id,
    String code,
    String name,
    SupplySourceType sourceType,
    double nominalInflowM3h,
    DataConfidence dataConfidence,
    boolean active,
    Instant createdAt,
    Instant updatedAt) {}
