package ar.gob.santotome.tanksight.alerting.application.usecase;

import ar.gob.santotome.tanksight.alerting.application.port.AlertingUseCase;
import ar.gob.santotome.tanksight.alerting.application.query.AlertViews.PagedView;
import ar.gob.santotome.tanksight.alerting.application.query.AlertViews.PublicAlertView;
import ar.gob.santotome.tanksight.alerting.domain.exception.AlertingDomainException;
import ar.gob.santotome.tanksight.alerting.domain.model.Alert;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertRuleConfig;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertRuleType;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertScopeType;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertStatus;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.ComplaintEvent;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.RuleEvaluationState;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.TankContext;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.TelemetrySampleEvent;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.ZoneContext;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.AlertOutboxPort;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.AlertRepositoryPort;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.NetworkMetadataPort;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.RuleStateRepositoryPort;
import ar.gob.santotome.tanksight.alerting.domain.service.AlertRuleEvaluator;
import ar.gob.santotome.tanksight.alerting.domain.service.AlertRuleEvaluator.HysteresisTransition;
import ar.gob.santotome.tanksight.alerting.domain.service.AlertRuleEvaluator.RuleCheckResult;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

public class AlertingApplicationService implements AlertingUseCase {

  private static final List<AlertRuleType> TELEMETRY_RULES =
      List.of(
          AlertRuleType.CRITICAL_LEVEL,
          AlertRuleType.LOW_ETA,
          AlertRuleType.LOW_INFLOW,
          AlertRuleType.LOW_OUTFLOW);

  private final AlertRepositoryPort alertRepository;
  private final RuleStateRepositoryPort ruleStateRepository;
  private final NetworkMetadataPort networkMetadata;
  private final AlertOutboxPort outboxPort;
  private final Clock clock;
  private final int maxPageSize;

  public AlertingApplicationService(
      AlertRepositoryPort alertRepository,
      RuleStateRepositoryPort ruleStateRepository,
      NetworkMetadataPort networkMetadata,
      AlertOutboxPort outboxPort,
      Clock clock,
      int maxPageSize) {
    this.alertRepository = alertRepository;
    this.ruleStateRepository = ruleStateRepository;
    this.networkMetadata = networkMetadata;
    this.outboxPort = outboxPort;
    this.clock = clock;
    this.maxPageSize = maxPageSize;
  }

  @Override
  @Transactional
  public void evaluateTelemetry(TelemetrySampleEvent event) {
    Instant now = Instant.now(clock);
    if (!ruleStateRepository.markEventProcessedIfAbsent(
        event.eventId(), "telemetry.sampled.v1", now)) {
      return;
    }
    List<AlertRuleConfig> allRules = networkMetadata.getEnabledRules();
    TankContext tank = networkMetadata.findTank(event.tankId()).orElse(null);
    ZoneContext zone = networkMetadata.findZoneByTank(event.tankId()).orElse(null);

    for (AlertRuleType ruleType : TELEMETRY_RULES) {
      Optional<AlertRuleConfig> ruleOpt =
          AlertRuleEvaluator.resolveEffectiveRule(allRules, ruleType, event.tankId());
      if (ruleOpt.isEmpty()) {
        continue;
      }
      AlertRuleConfig rule = ruleOpt.get();
      RuleCheckResult check = AlertRuleEvaluator.evaluateTelemetryRule(rule, event, tank);
      Optional<Alert> activeAlert =
          alertRepository.findActiveByScopeAndRule(AlertScopeType.TANK, event.tankId(), ruleType);
      RuleEvaluationState currentState =
          ruleStateRepository.findOrDefault(AlertScopeType.TANK, event.tankId(), ruleType, now);
      HysteresisTransition transition =
          AlertRuleEvaluator.applyHysteresis(
              currentState, check.breached(), rule.confirmationReadings(), activeAlert.isPresent(), now);
      ruleStateRepository.upsert(transition.nextState());

      if (transition.shouldOpen()) {
        Alert opened =
            alertRepository.save(
                new Alert(
                    UUID.randomUUID(),
                    AlertScopeType.TANK,
                    event.tankId(),
                    event.tankCode(),
                    zone != null ? zone.id() : null,
                    zone != null ? zone.code() : null,
                    zone != null ? zone.name() : null,
                    ruleType,
                    rule.severity(),
                    AlertStatus.OPEN,
                    AlertRuleEvaluator.derivedZoneStatusFor(ruleType),
                    check.observedValue(),
                    check.thresholdValue(),
                    check.operatorMessage(),
                    check.publicMessage(),
                    now,
                    null,
                    null,
                    null,
                    null,
                    now));
        outboxPort.appendAlertChanged(opened, "OPENED", event.correlationId(), now);
      } else if (transition.shouldAutoResolve() && activeAlert.isPresent()) {
        Alert existing = activeAlert.get();
        Alert resolved =
            alertRepository.update(
                new Alert(
                    existing.id(),
                    existing.scopeType(),
                    existing.scopeId(),
                    existing.tankCode(),
                    existing.zoneId(),
                    existing.zoneCode(),
                    existing.zoneName(),
                    existing.ruleType(),
                    existing.severity(),
                    AlertStatus.RESOLVED,
                    existing.derivedZoneStatus(),
                    check.observedValue(),
                    existing.thresholdValue(),
                    existing.message(),
                    existing.publicMessage(),
                    existing.openedAt(),
                    existing.acknowledgedAt(),
                    existing.acknowledgedBy(),
                    now,
                    "system:auto-resolve",
                    now));
        outboxPort.appendAlertChanged(resolved, "AUTO_RESOLVED", event.correlationId(), now);
      }
    }
  }

  @Override
  @Transactional
  public void evaluateComplaint(ComplaintEvent event) {
    Instant now = Instant.now(clock);
    if (!ruleStateRepository.markEventProcessedIfAbsent(
        event.eventId(), "complaint.changed.v1", now)) {
      return;
    }
    Optional<AlertRuleConfig> ruleOpt =
        AlertRuleEvaluator.resolveEffectiveRule(
            networkMetadata.getEnabledRules(), AlertRuleType.COMPLAINT_CLUSTER, null);
    if (ruleOpt.isEmpty()) {
      return;
    }
    AlertRuleConfig rule = ruleOpt.get();
    int windowMinutes = rule.windowMinutes() != null ? rule.windowMinutes() : 30;
    Instant since = event.occurredAt().minus(windowMinutes, ChronoUnit.MINUTES);
    long count =
        ruleStateRepository.recordAndCountZoneComplaints(
            event.eventId(), event.zoneId(), event.occurredAt(), since);

    if (count >= rule.thresholdValue()) {
      Optional<Alert> active =
          alertRepository.findActiveByScopeAndRule(
              AlertScopeType.ZONE, event.zoneId(), AlertRuleType.COMPLAINT_CLUSTER);
      if (active.isEmpty()) {
        ZoneContext zone = networkMetadata.findZoneById(event.zoneId()).orElse(null);
        Alert opened =
            alertRepository.save(
                new Alert(
                    UUID.randomUUID(),
                    AlertScopeType.ZONE,
                    event.zoneId(),
                    null,
                    event.zoneId(),
                    zone != null ? zone.code() : null,
                    zone != null ? zone.name() : null,
                    AlertRuleType.COMPLAINT_CLUSTER,
                    rule.severity(),
                    AlertStatus.OPEN,
                    AlertRuleEvaluator.derivedZoneStatusFor(AlertRuleType.COMPLAINT_CLUSTER),
                    (double) count,
                    rule.thresholdValue(),
                    "Complaint cluster detected in zone: " + count + " complaints in " + windowMinutes + " min",
                    "Múltiples reclamos en la zona",
                    now,
                    null,
                    null,
                    null,
                    null,
                    now));
        outboxPort.appendAlertChanged(opened, "OPENED", event.correlationId(), now);
      }
    }
  }

  @Override
  public PagedView<PublicAlertView> listPublicAlerts(int page, int size, boolean activeOnly) {
    int safePage = Math.max(0, page);
    int safeSize = clampPageSize(size);
    List<PublicAlertView> items =
        alertRepository.findPage(null, activeOnly, safePage * safeSize, safeSize).stream()
            .map(
                a ->
                    new PublicAlertView(
                        a.id(),
                        a.zoneId(),
                        a.zoneCode(),
                        a.zoneName(),
                        a.severity(),
                        a.status(),
                        a.derivedZoneStatus(),
                        a.publicMessage(),
                        a.openedAt(),
                        a.resolvedAt()))
            .toList();
    long total = alertRepository.count(null, activeOnly);
    return new PagedView<>(items, safePage, safeSize, total);
  }

  @Override
  public PagedView<Alert> listOperatorAlerts(int page, int size, AlertStatus status) {
    int safePage = Math.max(0, page);
    int safeSize = clampPageSize(size);
    List<Alert> items = alertRepository.findPage(status, false, safePage * safeSize, safeSize);
    long total = alertRepository.count(status, false);
    return new PagedView<>(items, safePage, safeSize, total);
  }

  @Override
  public List<Alert> listAllActiveAlerts() {
    return alertRepository.findAllActive();
  }

  @Override
  @Transactional
  public Alert acknowledge(UUID alertId, String actorId, String correlationId) {
    Alert existing =
        alertRepository
            .findById(alertId)
            .orElseThrow(
                () -> new AlertingDomainException("ALERT_NOT_FOUND", "Alert not found", 404));
    if (existing.status() != AlertStatus.OPEN) {
      throw new AlertingDomainException(
          "INVALID_ALERT_TRANSITION", "Only OPEN alerts can be acknowledged", 409);
    }
    Instant now = Instant.now(clock);
    Alert updated =
        alertRepository.update(
            new Alert(
                existing.id(),
                existing.scopeType(),
                existing.scopeId(),
                existing.tankCode(),
                existing.zoneId(),
                existing.zoneCode(),
                existing.zoneName(),
                existing.ruleType(),
                existing.severity(),
                AlertStatus.ACKNOWLEDGED,
                existing.derivedZoneStatus(),
                existing.observedValue(),
                existing.thresholdValue(),
                existing.message(),
                existing.publicMessage(),
                existing.openedAt(),
                now,
                actorId,
                existing.resolvedAt(),
                existing.resolvedBy(),
                now));
    outboxPort.appendAlertChanged(updated, "ACKNOWLEDGED", normalizeCorrelationId(correlationId), now);
    return updated;
  }

  @Override
  @Transactional
  public Alert resolve(UUID alertId, String actorId, String correlationId) {
    Alert existing =
        alertRepository
            .findById(alertId)
            .orElseThrow(
                () -> new AlertingDomainException("ALERT_NOT_FOUND", "Alert not found", 404));
    if (existing.status() == AlertStatus.RESOLVED) {
      throw new AlertingDomainException(
          "INVALID_ALERT_TRANSITION", "Alert is already resolved", 409);
    }
    Instant now = Instant.now(clock);
    Alert updated =
        alertRepository.update(
            new Alert(
                existing.id(),
                existing.scopeType(),
                existing.scopeId(),
                existing.tankCode(),
                existing.zoneId(),
                existing.zoneCode(),
                existing.zoneName(),
                existing.ruleType(),
                existing.severity(),
                AlertStatus.RESOLVED,
                existing.derivedZoneStatus(),
                existing.observedValue(),
                existing.thresholdValue(),
                existing.message(),
                existing.publicMessage(),
                existing.openedAt(),
                existing.acknowledgedAt(),
                existing.acknowledgedBy(),
                now,
                actorId,
                now));
    outboxPort.appendAlertChanged(updated, "RESOLVED", normalizeCorrelationId(correlationId), now);
    return updated;
  }

  private int clampPageSize(int requested) {
    if (requested < 1) {
      return Math.min(20, maxPageSize);
    }
    return Math.min(requested, maxPageSize);
  }

  private static String normalizeCorrelationId(String correlationId) {
    return (correlationId == null || correlationId.isBlank())
        ? UUID.randomUUID().toString()
        : correlationId.trim();
  }
}
