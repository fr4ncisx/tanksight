package ar.gob.santotome.tanksight.alerting.infrastructure.out.persistence;

import ar.gob.santotome.tanksight.alerting.domain.model.Alert;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertRuleType;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertScopeType;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertSeverity;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertStatus;
import ar.gob.santotome.tanksight.alerting.domain.model.DerivedZoneStatus;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.AlertRepositoryPort;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcAlertRepositoryAdapter implements AlertRepositoryPort {

  private final JdbcClient jdbcClient;

  public JdbcAlertRepositoryAdapter(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public Alert save(Alert a) {
    jdbcClient
        .sql(
            """
            INSERT INTO alerts
              (id, scope_type, scope_id, tank_code, zone_id, zone_code, zone_name, rule_type, severity,
               status, derived_zone_status, observed_value, threshold_value, message, public_message,
               opened_at, acknowledged_at, acknowledged_by, resolved_at, resolved_by, updated_at)
            VALUES
              (:id, :scopeType, :scopeId, :tankCode, :zoneId, :zoneCode, :zoneName, :ruleType, :severity,
               :status, :derivedZoneStatus, :observedValue, :thresholdValue, :message, :publicMessage,
               :openedAt, :acknowledgedAt, :acknowledgedBy, :resolvedAt, :resolvedBy, :updatedAt)
            """)
        .param("id", a.id())
        .param("scopeType", a.scopeType().name())
        .param("scopeId", a.scopeId())
        .param("tankCode", a.tankCode(), Types.VARCHAR)
        .param("zoneId", a.zoneId(), Types.OTHER)
        .param("zoneCode", a.zoneCode(), Types.VARCHAR)
        .param("zoneName", a.zoneName(), Types.VARCHAR)
        .param("ruleType", a.ruleType().name())
        .param("severity", a.severity().name())
        .param("status", a.status().name())
        .param("derivedZoneStatus", a.derivedZoneStatus().name())
        .param("observedValue", a.observedValue())
        .param("thresholdValue", a.thresholdValue())
        .param("message", a.message())
        .param("publicMessage", a.publicMessage())
        .param("openedAt", OffsetDateTime.ofInstant(a.openedAt(), ZoneOffset.UTC))
        .param(
            "acknowledgedAt",
            a.acknowledgedAt() != null
                ? OffsetDateTime.ofInstant(a.acknowledgedAt(), ZoneOffset.UTC)
                : null,
            Types.TIMESTAMP_WITH_TIMEZONE)
        .param("acknowledgedBy", a.acknowledgedBy(), Types.VARCHAR)
        .param(
            "resolvedAt",
            a.resolvedAt() != null
                ? OffsetDateTime.ofInstant(a.resolvedAt(), ZoneOffset.UTC)
                : null,
            Types.TIMESTAMP_WITH_TIMEZONE)
        .param("resolvedBy", a.resolvedBy(), Types.VARCHAR)
        .param("updatedAt", OffsetDateTime.ofInstant(a.updatedAt(), ZoneOffset.UTC))
        .update();
    return a;
  }

  @Override
  public Alert update(Alert a) {
    jdbcClient
        .sql(
            """
            UPDATE alerts
            SET status = :status,
                observed_value = :observedValue,
                acknowledged_at = :acknowledgedAt,
                acknowledged_by = :acknowledgedBy,
                resolved_at = :resolvedAt,
                resolved_by = :resolvedBy,
                updated_at = :updatedAt
            WHERE id = :id
            """)
        .param("id", a.id())
        .param("status", a.status().name())
        .param("observedValue", a.observedValue())
        .param(
            "acknowledgedAt",
            a.acknowledgedAt() != null
                ? OffsetDateTime.ofInstant(a.acknowledgedAt(), ZoneOffset.UTC)
                : null,
            Types.TIMESTAMP_WITH_TIMEZONE)
        .param("acknowledgedBy", a.acknowledgedBy(), Types.VARCHAR)
        .param(
            "resolvedAt",
            a.resolvedAt() != null
                ? OffsetDateTime.ofInstant(a.resolvedAt(), ZoneOffset.UTC)
                : null,
            Types.TIMESTAMP_WITH_TIMEZONE)
        .param("resolvedBy", a.resolvedBy(), Types.VARCHAR)
        .param("updatedAt", OffsetDateTime.ofInstant(a.updatedAt(), ZoneOffset.UTC))
        .update();
    return a;
  }

  @Override
  public Optional<Alert> findById(UUID id) {
    return jdbcClient
        .sql("SELECT * FROM alerts WHERE id = :id")
        .param("id", id)
        .query(this::mapRow)
        .optional();
  }

  @Override
  public Optional<Alert> findActiveByScopeAndRule(
      AlertScopeType scopeType, UUID scopeId, AlertRuleType ruleType) {
    return jdbcClient
        .sql(
            """
            SELECT * FROM alerts
            WHERE scope_type = :scopeType
              AND scope_id = :scopeId
              AND rule_type = :ruleType
              AND status IN ('OPEN', 'ACKNOWLEDGED')
            """)
        .param("scopeType", scopeType.name())
        .param("scopeId", scopeId)
        .param("ruleType", ruleType.name())
        .query(this::mapRow)
        .optional();
  }

  @Override
  public List<Alert> findPage(AlertStatus status, boolean activeOnly, int offset, int limit) {
    if (status != null) {
      return jdbcClient
          .sql(
              """
              SELECT * FROM alerts
              WHERE status = :status
              ORDER BY opened_at DESC
              LIMIT :limit OFFSET :offset
              """)
          .param("status", status.name())
          .param("limit", limit)
          .param("offset", offset)
          .query(this::mapRow)
          .list();
    }
    if (activeOnly) {
      return jdbcClient
          .sql(
              """
              SELECT * FROM alerts
              WHERE status IN ('OPEN', 'ACKNOWLEDGED')
              ORDER BY opened_at DESC
              LIMIT :limit OFFSET :offset
              """)
          .param("limit", limit)
          .param("offset", offset)
          .query(this::mapRow)
          .list();
    }
    return jdbcClient
        .sql("SELECT * FROM alerts ORDER BY opened_at DESC LIMIT :limit OFFSET :offset")
        .param("limit", limit)
        .param("offset", offset)
        .query(this::mapRow)
        .list();
  }

  @Override
  public long count(AlertStatus status, boolean activeOnly) {
    if (status != null) {
      return jdbcClient
          .sql("SELECT COUNT(*) FROM alerts WHERE status = :status")
          .param("status", status.name())
          .query(Long.class)
          .single();
    }
    if (activeOnly) {
      return jdbcClient
          .sql("SELECT COUNT(*) FROM alerts WHERE status IN ('OPEN', 'ACKNOWLEDGED')")
          .query(Long.class)
          .single();
    }
    return jdbcClient.sql("SELECT COUNT(*) FROM alerts").query(Long.class).single();
  }

  @Override
  public List<Alert> findAllActive() {
    return jdbcClient
        .sql(
            """
            SELECT * FROM alerts
            WHERE status IN ('OPEN', 'ACKNOWLEDGED')
            ORDER BY opened_at DESC
            """)
        .query(this::mapRow)
        .list();
  }

  private Alert mapRow(ResultSet rs, int rowNum) throws SQLException {
    OffsetDateTime ackAt = rs.getObject("acknowledged_at", OffsetDateTime.class);
    OffsetDateTime resAt = rs.getObject("resolved_at", OffsetDateTime.class);
    return new Alert(
        rs.getObject("id", UUID.class),
        AlertScopeType.valueOf(rs.getString("scope_type")),
        rs.getObject("scope_id", UUID.class),
        rs.getString("tank_code"),
        rs.getObject("zone_id", UUID.class),
        rs.getString("zone_code"),
        rs.getString("zone_name"),
        AlertRuleType.valueOf(rs.getString("rule_type")),
        AlertSeverity.valueOf(rs.getString("severity")),
        AlertStatus.valueOf(rs.getString("status")),
        DerivedZoneStatus.valueOf(rs.getString("derived_zone_status")),
        rs.getDouble("observed_value"),
        rs.getDouble("threshold_value"),
        rs.getString("message"),
        rs.getString("public_message"),
        rs.getObject("opened_at", OffsetDateTime.class).toInstant(),
        ackAt != null ? ackAt.toInstant() : null,
        rs.getString("acknowledged_by"),
        resAt != null ? resAt.toInstant() : null,
        rs.getString("resolved_by"),
        rs.getObject("updated_at", OffsetDateTime.class).toInstant());
  }
}
