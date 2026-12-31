package ar.gob.santotome.tanksight.network.infrastructure.out.messaging;

import ar.gob.santotome.tanksight.network.domain.model.NetworkOutboxRecord;
import ar.gob.santotome.tanksight.network.domain.port.OutboxRepositoryPort;
import ar.gob.santotome.tanksight.network.infrastructure.config.NetworkProperties;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class NetworkOutboxPublisher {

  private static final Logger log = LoggerFactory.getLogger(NetworkOutboxPublisher.class);
  private static final int PURGE_BATCH_SIZE = 5000;

  private final OutboxRepositoryPort outboxRepository;
  private final KafkaTemplate<String, String> kafkaTemplate;
  private final NetworkProperties properties;
  private final Clock clock;
  private final int retentionDays;

  public NetworkOutboxPublisher(
      OutboxRepositoryPort outboxRepository,
      KafkaTemplate<String, String> kafkaTemplate,
      NetworkProperties properties,
      Clock clock) {
    this(outboxRepository, kafkaTemplate, properties, clock, 7);
  }

  @Autowired
  public NetworkOutboxPublisher(
      OutboxRepositoryPort outboxRepository,
      KafkaTemplate<String, String> kafkaTemplate,
      NetworkProperties properties,
      Clock clock,
      @Value("${OUTBOX_RETENTION_DAYS:7}") int retentionDays) {
    this.outboxRepository = outboxRepository;
    this.kafkaTemplate = kafkaTemplate;
    this.properties = properties;
    this.clock = clock;
    this.retentionDays = Math.max(1, retentionDays);
  }

  @Scheduled(fixedDelayString = "${tanksight.network.outbox-poll-ms}")
  @Transactional
  public int publishPendingBatch() {
    List<NetworkOutboxRecord> batch = outboxRepository.claimBatch(properties.outboxBatchSize());
    int published = 0;
    for (NetworkOutboxRecord record : batch) {
      try {
        kafkaTemplate
            .send(record.topic(), record.eventKey(), record.payloadJson())
            .get(5, TimeUnit.SECONDS);
        outboxRepository.markPublished(record.id(), Instant.now(clock));
        published++;
      } catch (Exception ex) {
        log.warn("Failed to publish network outbox event {}", record.id(), ex);
        break;
      }
    }
    return published;
  }

  @Scheduled(fixedDelay = 3_600_000L, initialDelay = 600_000L)
  @Transactional
  public int purgeExpiredOutbox() {
    Instant cutoff = Instant.now(clock).minus(retentionDays, ChronoUnit.DAYS);
    int deleted = outboxRepository.purgePublishedBefore(cutoff, PURGE_BATCH_SIZE);
    if (deleted > 0) {
      log.info("event=OUTBOX_PURGED service=network deleted={} retentionDays={}", deleted, retentionDays);
    }
    return deleted;
  }
}
