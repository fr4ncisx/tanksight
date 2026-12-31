package ar.gob.santotome.tanksight.telemetry.infrastructure.out.persistence;

import ar.gob.santotome.tanksight.telemetry.domain.model.TelemetryOutboxRecord;
import ar.gob.santotome.tanksight.telemetry.domain.model.TelemetryReading;
import ar.gob.santotome.tanksight.telemetry.domain.port.TelemetryOutboxPort;
import ar.gob.santotome.tanksight.telemetry.infrastructure.config.TelemetryProperties;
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
public class JdbcTelemetryOutboxAdapter implements TelemetryOutboxPort {

  private final JdbcClient jdbcClient;
  private final JsonMapper jsonMapper;
  private final TelemetryProperties properties;

  public JdbcTelemetryOutboxAdapter(
      JdbcClient jdbcClient, JsonMapper jsonMapper, TelemetryProperties properties) {
    this.jdbcClient = jdbcClient;
    this.jsonMapper = jsonMapper;
    this.properties = properties;
  }

  @Override
  public void appendSampled(TelemetryReading r, String correlationId, Instant occurredAt) {
    UUID eventId = UUID.randomUUID();
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("readingId", r.readingId().toString());
    data.put("tankId", r.tankId().toString());
    data.put("tankCode", r.tankCode());
    data.put("sampledAt", r.sampledAt().toString());
    data.put("inflowM3h", r.inflowM3h());
    data.put("outflowM3h", r.outflowM3h());
    data.put("inflowLs", r.inflowLs());
    data.put("outflowLs", r.outflowLs());
    data.put("levelMeters", r.levelMeters());
    data.put("levelPct", r.levelPct());
    data.put("volumeM3", r.volumeM3());
    data.put("maxCapacityM3", r.maxCapacityM3());
    data.put("etaMinutes", r.etaMinutes());
    data.put("netFlowM3h", r.netFlowM3h());
    data.put("source", r.source());

    Map<String, Object> envelope = new LinkedHashMap<>();
    envelope.put("id", eventId.toString());
    envelope.put("type", "telemetry.sampled.v1");
    envelope.put("version", 1);
    envelope.put("occurredAt", occurredAt.toString());
    envelope.put("source", "telemetry-service");
    envelope.put("correlationId", correlationId);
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
        .param("topic", properties.telemetrySampledTopic())
        .param("eventKey", r.tankId().toString())
        .param("eventType", "telemetry.sampled.v1")
        .param("correlationId", correlationId)
        .param("payloadJson", payloadJson)
        .param("createdAt", OffsetDateTime.ofInstant(occurredAt, ZoneOffset.UTC))
        .update();
  }

  @Override
  public List<TelemetryOutboxRecord> claimBatch(int batchSize) {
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

  private TelemetryOutboxRecord mapRow(ResultSet rs, int rowNum) throws SQLException {
    OffsetDateTime pub = rs.getObject("published_at", OffsetDateTime.class);
    return new TelemetryOutboxRecord(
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
