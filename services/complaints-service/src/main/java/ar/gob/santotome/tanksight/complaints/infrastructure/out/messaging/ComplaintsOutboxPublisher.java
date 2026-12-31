package ar.gob.santotome.tanksight.complaints.infrastructure.out.messaging;

import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.OutboxRecord;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.ComplaintsOutboxPort;
import ar.gob.santotome.tanksight.complaints.infrastructure.config.ComplaintsProperties;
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
public class ComplaintsOutboxPublisher {

  private static final Logger log = LoggerFactory.getLogger(ComplaintsOutboxPublisher.class);
  private static final int PURGE_BATCH_SIZE = 5000;

  private final ComplaintsOutboxPort outboxPort;
  private final KafkaTemplate<String, String> kafkaTemplate;
  private final ComplaintsProperties properties;
  private final Clock clock;
  private final int retentionDays;

  public ComplaintsOutboxPublisher(
      ComplaintsOutboxPort outboxPort,
      KafkaTemplate<String, String> kafkaTemplate,
      ComplaintsProperties properties,
      Clock clock) {
    this(outboxPort, kafkaTemplate, properties, clock, 7);
  }

  @Autowired
  public ComplaintsOutboxPublisher(
      ComplaintsOutboxPort outboxPort,
      KafkaTemplate<String, String> kafkaTemplate,
      ComplaintsProperties properties,
      Clock clock,
      @Value("${OUTBOX_RETENTION_DAYS:7}") int retentionDays) {
    this.outboxPort = outboxPort;
    this.kafkaTemplate = kafkaTemplate;
    this.properties = properties;
    this.clock = clock;
    this.retentionDays = Math.max(1, retentionDays);
  }

  @Scheduled(fixedDelayString = "${tanksight.complaints.outbox-poll-ms}")
  @Transactional
  public int publishPendingBatch() {
    List<OutboxRecord> batch = outboxPort.claimBatch(properties.outboxBatchSize());
    int published = 0;
    for (OutboxRecord record : batch) {
      try {
        kafkaTemplate
            .send(record.topic(), record.eventKey(), record.payloadJson())
            .get(5, TimeUnit.SECONDS);
        outboxPort.markPublished(record.id(), Instant.now(clock));
        published++;
      } catch (Exception ex) {
        log.warn("Failed to publish complaint outbox event {}", record.id(), ex);
        break;
      }
    }
    return published;
  }

  @Scheduled(fixedDelay = 3_600_000L, initialDelay = 600_000L)
  @Transactional
  public int purgeExpiredOutbox() {
    Instant cutoff = Instant.now(clock).minus(retentionDays, ChronoUnit.DAYS);
    int deleted = outboxPort.purgePublishedBefore(cutoff, PURGE_BATCH_SIZE);
    if (deleted > 0) {
      log.info("event=OUTBOX_PURGED service=complaints deleted={} retentionDays={}", deleted, retentionDays);
    }
    return deleted;
  }
}
