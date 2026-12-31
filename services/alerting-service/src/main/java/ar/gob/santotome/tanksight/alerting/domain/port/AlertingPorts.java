package ar.gob.santotome.tanksight.alerting.domain.port;

import ar.gob.santotome.tanksight.alerting.domain.model.Alert;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertRuleConfig;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertRuleType;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertScopeType;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertStatus;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.AlertOutboxRecord;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.RuleEvaluationState;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.TankContext;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.ZoneContext;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class AlertingPorts {

  private AlertingPorts() {}

  public interface AlertRepositoryPort {
    Alert save(Alert alert);

    Alert update(Alert alert);

    Optional<Alert> findById(UUID id);

    Optional<Alert> findActiveByScopeAndRule(
        AlertScopeType scopeType, UUID scopeId, AlertRuleType ruleType);

    List<Alert> findPage(AlertStatus status, boolean activeOnly, int offset, int limit);

    long count(AlertStatus status, boolean activeOnly);

    List<Alert> findAllActive();
  }

  public interface RuleStateRepositoryPort {
    RuleEvaluationState findOrDefault(
        AlertScopeType scopeType, UUID scopeId, AlertRuleType ruleType, Instant now);

    void upsert(RuleEvaluationState state);

    boolean markEventProcessedIfAbsent(UUID eventId, String eventType, Instant now);

    long recordAndCountZoneComplaints(UUID eventId, UUID zoneId, Instant occurredAt, Instant since);
  }

  public interface NetworkMetadataPort {
    List<AlertRuleConfig> getEnabledRules();

    Optional<TankContext> findTank(UUID tankId);

    Optional<ZoneContext> findZoneByTank(UUID tankId);

    Optional<ZoneContext> findZoneById(UUID zoneId);

    void invalidateCache();
  }

  public interface AlertOutboxPort {
    void appendAlertChanged(Alert alert, String action, String correlationId, Instant occurredAt);

    List<AlertOutboxRecord> claimBatch(int batchSize);

    void markPublished(UUID outboxId, Instant publishedAt);

    default int purgePublishedBefore(Instant cutoff, int batchSize) {
      return 0;
    }
  }
}
