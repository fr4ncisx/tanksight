package ar.gob.santotome.tanksight.alerting.infrastructure.out.persistence;

import ar.gob.santotome.tanksight.alerting.domain.model.Alert;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.AlertOutboxRecord;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.AlertOutboxPort;
import ar.gob.santotome.tanksight.alerting.infrastructure.config.AlertingProperties;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class JdbcAlertOutboxAdapter implements AlertOutboxPort {

  private final JdbcClient jdbcClient;
  private final JsonMapper jsonMapper;
  private final AlertingProperties properties;

  public JdbcAlertOutboxAdapter(
      JdbcClient jdbcClient, JsonMapper jsonMapper, AlertingProperties properties) {
    this.jdbcClient = jdbcClient;
    this.jsonMapper = jsonMapper;
    this.properties = properties;
  }

  @Override
  public void appendAlertChanged(
      Alert alert, String action, String correlationId, Instant occurredAt) {
    UUID eventId = UUID.randomUUID();
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("alertId", alert.id().toString());
    data.put("scopeType", alert.scopeType().name());
    data.put("scopeId", alert.scopeId().toString());
    data.put("zoneId", alert.zoneId() != null ? alert.zoneId().toString() : null);
    data.put("zoneCode", alert.zoneCode());
    data.put("zoneName", alert.zoneName());
    data.put("ruleType", alert.ruleType().name());
    data.put("severity", alert.severity().name());
    data.put("status", alert.status().name());
    data.put("action", action);
    data.put("derivedZoneStatus", alert.derivedZoneStatus().name());
    data.put("publicMessage", alert.publicMessage());
    data.put("openedAt", alert.openedAt().toString());
    data.put("resolvedAt", alert.resolvedAt() != null ? alert.resolvedAt().toString() : null);

    Map<String, Object> envelope = new LinkedHashMap<>();
    envelope.put("id", eventId.toString());
    envelope.put("type", "alert.changed.v1");
    envelope.put("version", 1);
    envelope.put("occurredAt", occurredAt.toString());
    envelope.put("source", "alerting-service");
    envelope.put("correlationId", correlationId != null ? correlationId : eventId.toString());
    envelope.put("data", data);

    String payloadJson = jsonMapper.writeValueAsString(envelope);
    jdbcClient
        .sql(
            """
            INSERT INTO outbox_events
              (id, topic, event_key, event_type, correlation_id, payload_json, created_at, published_at)
            VALUES
              (:id, :topic, :eventKey, :eventType, :correlationId, :payloadJson, :createdAt, NULL)
            """)
        .param("id", eventId)
        .param("topic", properties.alertChangedTopic())
        .param("eventKey", alert.scopeId().toString())
        .param("eventType", "alert.changed.v1")
        .param("correlationId", correlationId != null ? correlationId : eventId.toString())
        .param("payloadJson", payloadJson)
        .param("createdAt", OffsetDateTime.ofInstant(occurredAt, ZoneOffset.UTC))
        .update();
  }

  @Override
  public List<AlertOutboxRecord> claimBatch(int batchSize) {
    return jdbcClient
        .sql(
            """
            SELECT *
            FROM outbox_events
            WHERE published_at IS NULL
            ORDER BY created_at ASC
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """)
        .param("limit", batchSize)
        .query(this::mapRow)
        .list();
  }

  @Override
  public void markPublished(UUID outboxId, Instant publishedAt) {
    jdbcClient
        .sql("UPDATE outbox_events SET published_at = :publishedAt WHERE id = :id")
        .param("id", outboxId)
        .param("publishedAt", OffsetDateTime.ofInstant(publishedAt, ZoneOffset.UTC))
        .update();
  }

  @Override
  public int purgePublishedBefore(Instant cutoff, int batchSize) {
    return jdbcClient
        .sql(
            """
            DELETE FROM outbox_events
            WHERE id IN (
              SELECT id
              FROM outbox_events
              WHERE published_at IS NOT NULL AND published_at < :cutoff
              ORDER BY published_at ASC
              LIMIT :limit
            )
            """)
        .param("cutoff", OffsetDateTime.ofInstant(cutoff, ZoneOffset.UTC))
        .param("limit", batchSize)
        .update();
  }

  private AlertOutboxRecord mapRow(ResultSet rs, int rowNum) throws SQLException {
    OffsetDateTime pub = rs.getObject("published_at", OffsetDateTime.class);
    return new AlertOutboxRecord(
        rs.getObject("id", UUID.class),
        rs.getString("topic"),
        rs.getString("event_key"),
        rs.getString("event_type"),
        rs.getString("correlation_id"),
        rs.getString("payload_json"),
        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
        pub != null ? pub.toInstant() : null);
  }
}
