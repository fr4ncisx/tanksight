package ar.gob.santotome.tanksight.telemetry.domain.model;

import java.time.Instant;

public record AggregatedFlowBucket(
    Instant bucketStart,
    double totalInflowM3h,
    double totalOutflowM3h,
    double totalInflowLs,
    double totalOutflowLs,
    long sampleCount) {}
