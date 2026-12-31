package ar.gob.santotome.tanksight.alerting.infrastructure.out.messaging;

import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.AlertOutboxRecord;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.AlertOutboxPort;
import ar.gob.santotome.tanksight.alerting.infrastructure.config.AlertingProperties;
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
public class AlertOutboxPublisher {

  private static final Logger log = LoggerFactory.getLogger(AlertOutboxPublisher.class);
  private static final int PURGE_BATCH_SIZE = 5000;

  private final AlertOutboxPort outboxPort;
  private final KafkaTemplate<String, String> kafkaTemplate;
  private final AlertingProperties properties;
  private final Clock clock;
  private final int retentionDays;

  public AlertOutboxPublisher(
      AlertOutboxPort outboxPort,
      KafkaTemplate<String, String> kafkaTemplate,
      AlertingProperties properties,
      Clock clock) {
    this(outboxPort, kafkaTemplate, properties, clock, 7);
  }

  @Autowired
  public AlertOutboxPublisher(
      AlertOutboxPort outboxPort,
      KafkaTemplate<String, String> kafkaTemplate,
      AlertingProperties properties,
      Clock clock,
      @Value("${OUTBOX_RETENTION_DAYS:7}") int retentionDays) {
    this.outboxPort = outboxPort;
    this.kafkaTemplate = kafkaTemplate;
    this.properties = properties;
    this.clock = clock;
    this.retentionDays = Math.max(1, retentionDays);
  }

  @Scheduled(fixedDelayString = "${tanksight.alerting.outbox-poll-ms}")
  @Transactional
  public int publishPendingBatch() {
    List<AlertOutboxRecord> batch = outboxPort.claimBatch(properties.outboxBatchSize());
    int published = 0;
    for (AlertOutboxRecord record : batch) {
      try {
        kafkaTemplate
            .send(record.topic(), record.eventKey(), record.payloadJson())
            .get(5, TimeUnit.SECONDS);
        outboxPort.markPublished(record.id(), Instant.now(clock));
        published++;
      } catch (Exception ex) {
        log.warn("Failed to publish alert outbox event {}", record.id(), ex);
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
      log.info("event=OUTBOX_PURGED service=alerting deleted={} retentionDays={}", deleted, retentionDays);
    }
    return deleted;
  }
}
