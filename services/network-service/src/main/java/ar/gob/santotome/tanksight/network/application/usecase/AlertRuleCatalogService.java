package ar.gob.santotome.tanksight.network.application.usecase;

import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateAlertRuleCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.UpdateAlertRuleCommand;
import ar.gob.santotome.tanksight.network.application.query.PagedView;
import ar.gob.santotome.tanksight.network.domain.event.NetworkChangedEventData;
import ar.gob.santotome.tanksight.network.domain.exception.NetworkDomainException;
import ar.gob.santotome.tanksight.network.domain.model.AlertRule;
import ar.gob.santotome.tanksight.network.domain.model.AlertSeverity;
import ar.gob.santotome.tanksight.network.domain.port.AlertRuleRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.OutboxRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.TankRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.service.NetworkDomainValidator;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class AlertRuleCatalogService {

  private final TankRepositoryPort tankRepository;
  private final AlertRuleRepositoryPort alertRuleRepository;
  private final OutboxRepositoryPort outboxRepository;
  private final Clock clock;
  private final int maxPageSize;

  public AlertRuleCatalogService(
      TankRepositoryPort tankRepository,
      AlertRuleRepositoryPort alertRuleRepository,
      OutboxRepositoryPort outboxRepository,
      Clock clock,
      int maxPageSize) {
    this.tankRepository = tankRepository;
    this.alertRuleRepository = alertRuleRepository;
    this.outboxRepository = outboxRepository;
    this.clock = clock;
    this.maxPageSize = maxPageSize;
  }

  public PagedView<AlertRule> listAlertRules(int page, int size) {
    int safePage = Math.max(0, page);
    int safeSize = CatalogSupport.clampPageSize(size, maxPageSize);
    List<AlertRule> items = alertRuleRepository.findPage(safePage * safeSize, safeSize);
    return new PagedView<>(items, safePage, safeSize, alertRuleRepository.count());
  }

  public List<AlertRule> listAllEnabledAlertRules() {
    return alertRuleRepository.findAllEnabled();
  }

  public AlertRule createAlertRule(CreateAlertRuleCommand command) {
    NetworkDomainValidator.validateAlertRule(
        command.ruleType(),
        command.thresholdValue(),
        command.windowMinutes(),
        command.confirmationReadings());
    if (command.tankId() != null) {
      CatalogSupport.ensureTankExists(tankRepository, command.tankId());
    }
    if (alertRuleRepository.findByTypeAndTank(command.ruleType(), command.tankId()).isPresent()) {
      throw new NetworkDomainException(
          "ALERT_RULE_CONFLICT", "Alert rule already exists for this scope", 409);
    }
    Instant now = Instant.now(clock);
    AlertRule saved =
        alertRuleRepository.save(
            new AlertRule(
                UUID.randomUUID(),
                command.ruleType(),
                command.tankId(),
                command.thresholdValue(),
                command.windowMinutes(),
                command.confirmationReadings(),
                command.severity() != null ? command.severity() : AlertSeverity.WARNING,
                command.enabled(),
                now,
                now));
    outboxRepository.append(
        new NetworkChangedEventData("ALERT_RULE", saved.id(), "CREATED", saved.tankId(), null),
        CatalogSupport.normalizeCorrelationId(command.correlationId()),
        now);
    return saved;
  }

  public AlertRule updateAlertRule(UpdateAlertRuleCommand command) {
    AlertRule existing =
        alertRuleRepository
            .findById(command.id())
            .orElseThrow(
                () ->
                    new NetworkDomainException("ALERT_RULE_NOT_FOUND", "Alert rule not found", 404));
    double threshold =
        command.thresholdValue() != null ? command.thresholdValue() : existing.thresholdValue();
    Integer windowMinutes =
        command.windowMinutes() != null ? command.windowMinutes() : existing.windowMinutes();
    int confirmation =
        command.confirmationReadings() != null
            ? command.confirmationReadings()
            : existing.confirmationReadings();
    NetworkDomainValidator.validateAlertRule(
        existing.ruleType(), threshold, windowMinutes, confirmation);
    Instant now = Instant.now(clock);
    AlertRule updated =
        alertRuleRepository.update(
            new AlertRule(
                existing.id(),
                existing.ruleType(),
                existing.tankId(),
                threshold,
                windowMinutes,
                confirmation,
                command.severity() != null ? command.severity() : existing.severity(),
                command.enabled() != null ? command.enabled() : existing.enabled(),
                existing.createdAt(),
                now));
    outboxRepository.append(
        new NetworkChangedEventData(
            "ALERT_RULE", updated.id(), "UPDATED", updated.tankId(), null),
        CatalogSupport.normalizeCorrelationId(command.correlationId()),
        now);
    return updated;
  }
}
