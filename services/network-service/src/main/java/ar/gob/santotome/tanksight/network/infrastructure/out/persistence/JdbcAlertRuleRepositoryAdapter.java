package ar.gob.santotome.tanksight.network.infrastructure.out.persistence;

import ar.gob.santotome.tanksight.network.domain.model.AlertRule;
import ar.gob.santotome.tanksight.network.domain.model.AlertRuleType;
import ar.gob.santotome.tanksight.network.domain.model.AlertSeverity;
import ar.gob.santotome.tanksight.network.domain.port.AlertRuleRepositoryPort;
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
public class JdbcAlertRuleRepositoryAdapter implements AlertRuleRepositoryPort {

  private final JdbcClient jdbcClient;

  public JdbcAlertRuleRepositoryAdapter(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public AlertRule save(AlertRule rule) {
    jdbcClient
        .sql(
            """
            INSERT INTO alert_rules
              (id, rule_type, tank_id, threshold_value, window_minutes, confirmation_readings, severity, enabled, created_at, updated_at)
            VALUES
              (:id, :ruleType, :tankId, :thresholdValue, :windowMinutes, :confirmationReadings, :severity, :enabled, :createdAt, :updatedAt)
            """)
        .param("id", rule.id())
        .param("ruleType", rule.ruleType().name())
        .param("tankId", rule.tankId(), Types.OTHER)
        .param("thresholdValue", rule.thresholdValue())
        .param("windowMinutes", rule.windowMinutes(), Types.INTEGER)
        .param("confirmationReadings", rule.confirmationReadings())
        .param("severity", rule.severity().name())
        .param("enabled", rule.enabled())
        .param("createdAt", OffsetDateTime.ofInstant(rule.createdAt(), ZoneOffset.UTC))
        .param("updatedAt", OffsetDateTime.ofInstant(rule.updatedAt(), ZoneOffset.UTC))
        .update();
    return rule;
  }

  @Override
  public AlertRule update(AlertRule rule) {
    jdbcClient
        .sql(
            """
            UPDATE alert_rules
            SET threshold_value = :thresholdValue,
                window_minutes = :windowMinutes,
                confirmation_readings = :confirmationReadings,
                severity = :severity,
                enabled = :enabled,
                updated_at = :updatedAt
            WHERE id = :id
            """)
        .param("id", rule.id())
        .param("thresholdValue", rule.thresholdValue())
        .param("windowMinutes", rule.windowMinutes(), Types.INTEGER)
        .param("confirmationReadings", rule.confirmationReadings())
        .param("severity", rule.severity().name())
        .param("enabled", rule.enabled())
        .param("updatedAt", OffsetDateTime.ofInstant(rule.updatedAt(), ZoneOffset.UTC))
        .update();
    return rule;
  }

  @Override
  public Optional<AlertRule> findById(UUID id) {
    return jdbcClient
        .sql("SELECT * FROM alert_rules WHERE id = :id")
        .param("id", id)
        .query(this::mapRow)
        .optional();
  }

  @Override
  public Optional<AlertRule> findByTypeAndTank(AlertRuleType ruleType, UUID tankId) {
    if (tankId == null) {
      return jdbcClient
          .sql("SELECT * FROM alert_rules WHERE rule_type = :ruleType AND tank_id IS NULL")
          .param("ruleType", ruleType.name())
          .query(this::mapRow)
          .optional();
    }
    return jdbcClient
        .sql("SELECT * FROM alert_rules WHERE rule_type = :ruleType AND tank_id = :tankId")
        .param("ruleType", ruleType.name())
        .param("tankId", tankId)
        .query(this::mapRow)
        .optional();
  }

  @Override
  public List<AlertRule> findPage(int offset, int limit) {
    return jdbcClient
        .sql(
            """
            SELECT * FROM alert_rules
            ORDER BY rule_type ASC, tank_id NULLS FIRST
            LIMIT :limit OFFSET :offset
            """)
        .param("limit", limit)
        .param("offset", offset)
        .query(this::mapRow)
        .list();
  }

  @Override
  public List<AlertRule> findAllEnabled() {
    return jdbcClient
        .sql(
            """
            SELECT * FROM alert_rules
            WHERE enabled = TRUE
            ORDER BY rule_type ASC, tank_id NULLS FIRST
            """)
        .query(this::mapRow)
        .list();
  }

  @Override
  public long count() {
    return jdbcClient.sql("SELECT COUNT(*) FROM alert_rules").query(Long.class).single();
  }

  private AlertRule mapRow(ResultSet rs, int rowNum) throws SQLException {
    Object windowObj = rs.getObject("window_minutes");
    return new AlertRule(
        rs.getObject("id", UUID.class),
        AlertRuleType.valueOf(rs.getString("rule_type")),
        rs.getObject("tank_id", UUID.class),
        rs.getDouble("threshold_value"),
        windowObj != null ? ((Number) windowObj).intValue() : null,
        rs.getInt("confirmation_readings"),
        AlertSeverity.valueOf(rs.getString("severity")),
        rs.getBoolean("enabled"),
        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
        rs.getObject("updated_at", OffsetDateTime.class).toInstant());
  }
}
