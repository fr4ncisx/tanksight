package ar.gob.santotome.tanksight.alerting.infrastructure.out.persistence;

import ar.gob.santotome.tanksight.alerting.domain.model.AlertRuleType;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertScopeType;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.RuleEvaluationState;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.RuleStateRepositoryPort;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcRuleStateRepositoryAdapter implements RuleStateRepositoryPort {

  private final JdbcClient jdbcClient;

  public JdbcRuleStateRepositoryAdapter(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public RuleEvaluationState findOrDefault(
      AlertScopeType scopeType, UUID scopeId, AlertRuleType ruleType, Instant now) {
    return jdbcClient
        .sql(
            """
            SELECT * FROM rule_evaluation_states
            WHERE scope_type = :scopeType AND scope_id = :scopeId AND rule_type = :ruleType
            """)
        .param("scopeType", scopeType.name())
        .param("scopeId", scopeId)
        .param("ruleType", ruleType.name())
        .query(this::mapState)
        .optional()
        .orElse(new RuleEvaluationState(scopeType, scopeId, ruleType, 0, 0, now));
  }

  @Override
  public void upsert(RuleEvaluationState state) {
    jdbcClient
        .sql(
            """
            INSERT INTO rule_evaluation_states
              (scope_type, scope_id, rule_type, consecutive_breaches, consecutive_normals, updated_at)
            VALUES
              (:scopeType, :scopeId, :ruleType, :breaches, :normals, :updatedAt)
            ON CONFLICT (scope_type, scope_id, rule_type)
            DO UPDATE SET
              consecutive_breaches = EXCLUDED.consecutive_breaches,
              consecutive_normals = EXCLUDED.consecutive_normals,
              updated_at = EXCLUDED.updated_at
            """)
        .param("scopeType", state.scopeType().name())
        .param("scopeId", state.scopeId())
        .param("ruleType", state.ruleType().name())
        .param("breaches", state.consecutiveBreaches())
        .param("normals", state.consecutiveNormals())
        .param("updatedAt", OffsetDateTime.ofInstant(state.updatedAt(), ZoneOffset.UTC))
        .update();
  }

  @Override
  public boolean markEventProcessedIfAbsent(UUID eventId, String eventType, Instant now) {
    int rows =
        jdbcClient
            .sql(
                """
                INSERT INTO processed_events (event_id, event_type, processed_at)
                VALUES (:eventId, :eventType, :processedAt)
                ON CONFLICT (event_id) DO NOTHING
                """)
            .param("eventId", eventId)
            .param("eventType", eventType)
            .param("processedAt", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
            .update();
    return rows > 0;
  }

  @Override
  public long recordAndCountZoneComplaints(
      UUID eventId, UUID zoneId, Instant occurredAt, Instant since) {
    jdbcClient
        .sql(
            """
            INSERT INTO complaint_window_events (event_id, zone_id, occurred_at)
            VALUES (:eventId, :zoneId, :occurredAt)
            ON CONFLICT (event_id) DO NOTHING
            """)
        .param("eventId", eventId)
        .param("zoneId", zoneId)
        .param("occurredAt", OffsetDateTime.ofInstant(occurredAt, ZoneOffset.UTC))
        .update();
    return jdbcClient
        .sql(
            """
            SELECT COUNT(*) FROM complaint_window_events
            WHERE zone_id = :zoneId AND occurred_at >= :since
            """)
        .param("zoneId", zoneId)
        .param("since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC))
        .query(Long.class)
        .single();
  }

  private RuleEvaluationState mapState(ResultSet rs, int rowNum) throws SQLException {
    return new RuleEvaluationState(
        AlertScopeType.valueOf(rs.getString("scope_type")),
        rs.getObject("scope_id", UUID.class),
        AlertRuleType.valueOf(rs.getString("rule_type")),
        rs.getInt("consecutive_breaches"),
        rs.getInt("consecutive_normals"),
        rs.getObject("updated_at", OffsetDateTime.class).toInstant());
  }
}
