package ar.gob.santotome.tanksight.network.domain.port;

import ar.gob.santotome.tanksight.network.domain.event.NetworkChangedEventData;
import ar.gob.santotome.tanksight.network.domain.model.NetworkOutboxRecord;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxRepositoryPort {

  void append(NetworkChangedEventData eventData, String correlationId, Instant occurredAt);

  List<NetworkOutboxRecord> claimBatch(int batchSize);

  void markPublished(UUID outboxId, Instant publishedAt);

  default int purgePublishedBefore(Instant cutoff, int batchSize) {
    return 0;
  }
}
