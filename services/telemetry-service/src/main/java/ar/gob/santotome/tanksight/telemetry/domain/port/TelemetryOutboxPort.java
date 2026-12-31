package ar.gob.santotome.tanksight.telemetry.domain.port;

import ar.gob.santotome.tanksight.telemetry.domain.model.TelemetryOutboxRecord;
import ar.gob.santotome.tanksight.telemetry.domain.model.TelemetryReading;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface TelemetryOutboxPort {

  void appendSampled(TelemetryReading reading, String correlationId, Instant occurredAt);

  List<TelemetryOutboxRecord> claimBatch(int batchSize);

  void markPublished(UUID outboxId, Instant publishedAt);

  default int purgePublishedBefore(Instant cutoff, int batchSize) {
    return 0;
  }
}
