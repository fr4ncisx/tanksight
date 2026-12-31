package ar.gob.santotome.tanksight.telemetry.domain.port;

import ar.gob.santotome.tanksight.telemetry.domain.model.AggregatedFlowBucket;
import ar.gob.santotome.tanksight.telemetry.domain.model.TelemetryReading;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TelemetryRepositoryPort {

  boolean insertIfAbsent(TelemetryReading reading);

  Optional<TelemetryReading> findByTankAndTimestamp(UUID tankId, Instant sampledAt);

  List<TelemetryReading> findLatestPerTank();

  List<TelemetryReading> findTankHistory(
      UUID tankId, Instant since, int offset, int limit);

  long countTankHistory(UUID tankId, Instant since);

  List<AggregatedFlowBucket> findAggregatedFlow(Instant since, String bucketInterval);
}
