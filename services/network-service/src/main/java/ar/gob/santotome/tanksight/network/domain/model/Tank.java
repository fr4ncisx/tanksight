package ar.gob.santotome.tanksight.network.domain.model;

import java.time.Instant;
import java.util.UUID;

public record Tank(
    UUID id,
    String code,
    String name,
    TankGeometryType geometryType,
    Double radiusMeters,
    Double baseAreaM2,
    double maxHeightMeters,
    double maxCapacityM3,
    double latitude,
    double longitude,
    double baselineInflowM3h,
    double baselineOutflowM3h,
    UUID supplySourceId,
    UUID upstreamTankId,
    DataConfidence dataConfidence,
    boolean active,
    Instant createdAt,
    Instant updatedAt) {}
