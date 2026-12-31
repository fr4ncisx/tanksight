package ar.gob.santotome.tanksight.alerting.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ar.gob.santotome.tanksight.alerting.domain.exception.AlertingDomainException;
import ar.gob.santotome.tanksight.alerting.domain.model.Alert;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertRuleConfig;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertRuleType;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertScopeType;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertSeverity;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertStatus;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.ComplaintEvent;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.RuleEvaluationState;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.TankContext;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.TelemetrySampleEvent;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.ZoneContext;
import ar.gob.santotome.tanksight.alerting.domain.model.DerivedZoneStatus;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.AlertOutboxPort;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.AlertRepositoryPort;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.NetworkMetadataPort;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.RuleStateRepositoryPort;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AlertingApplicationServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-25T12:00:00Z");
  private final AlertRepositoryPort alertRepo = mock(AlertRepositoryPort.class);
  private final RuleStateRepositoryPort stateRepo = mock(RuleStateRepositoryPort.class);
  private final NetworkMetadataPort metadata = mock(NetworkMetadataPort.class);
  private final AlertOutboxPort outbox = mock(AlertOutboxPort.class);
  private final AlertingApplicationService service =
      new AlertingApplicationService(
          alertRepo, stateRepo, metadata, outbox, Clock.fixed(NOW, ZoneOffset.UTC), 20);

  @Test
  void autoResolvesActiveAlertAndSkipsDuplicateEvents() {
    UUID evDup = UUID.randomUUID();
    when(stateRepo.markEventProcessedIfAbsent(evDup, "telemetry.sampled.v1", NOW))
        .thenReturn(false);
    service.evaluateTelemetry(
        new TelemetrySampleEvent(evDup, UUID.randomUUID(), "T1", NOW, 100, 90, 50, null, "c"));
    verify(metadata, never()).getEnabledRules();

    UUID evOk = UUID.randomUUID();
    UUID tankId = UUID.randomUUID();
    UUID zoneId = UUID.randomUUID();
    Alert existing =
        new Alert(
            UUID.randomUUID(),
            AlertScopeType.TANK,
            tankId,
            "T1",
            zoneId,
            "Z1",
            "Zona 1",
            AlertRuleType.CRITICAL_LEVEL,
            AlertSeverity.CRITICAL,
            AlertStatus.OPEN,
            DerivedZoneStatus.OUT_OF_SERVICE,
            10.0,
            20.0,
            "msg",
            "pub",
            NOW,
            null,
            null,
            null,
            null,
            NOW);
    when(stateRepo.markEventProcessedIfAbsent(evOk, "telemetry.sampled.v1", NOW)).thenReturn(true);
    when(metadata.getEnabledRules())
        .thenReturn(
            List.of(
                new AlertRuleConfig(
                    UUID.randomUUID(),
                    AlertRuleType.CRITICAL_LEVEL,
                    null,
                    20.0,
                    null,
                    1,
                    AlertSeverity.CRITICAL,
                    true)));
    when(metadata.findTank(tankId)).thenReturn(Optional.of(new TankContext(tankId, "T1", 100, 90)));
    when(metadata.findZoneByTank(tankId))
        .thenReturn(Optional.of(new ZoneContext(zoneId, "Z1", "Zona 1", tankId)));
    when(alertRepo.findActiveByScopeAndRule(AlertScopeType.TANK, tankId, AlertRuleType.CRITICAL_LEVEL))
        .thenReturn(Optional.of(existing));
    when(stateRepo.findOrDefault(AlertScopeType.TANK, tankId, AlertRuleType.CRITICAL_LEVEL, NOW))
        .thenReturn(new RuleEvaluationState(AlertScopeType.TANK, tankId, AlertRuleType.CRITICAL_LEVEL, 0, 0, NOW));
    when(alertRepo.update(any())).thenAnswer(inv -> inv.getArgument(0));

    service.evaluateTelemetry(
        new TelemetrySampleEvent(evOk, tankId, "T1", NOW, 100, 90, 50, null, "corr"));

    verify(outbox).appendAlertChanged(any(), eq("AUTO_RESOLVED"), eq("corr"), eq(NOW));
  }

  @Test
  void handlesComplaintEdgesPaginationClampingAndLifecycleErrors() {
    UUID evDup = UUID.randomUUID();
    UUID zoneId = UUID.randomUUID();
    when(stateRepo.markEventProcessedIfAbsent(evDup, "complaint.changed.v1", NOW))
        .thenReturn(false);
    service.evaluateComplaint(new ComplaintEvent(evDup, zoneId, NOW, "c"));
    verify(metadata, never()).getEnabledRules();

    UUID evNoRule = UUID.randomUUID();
    when(stateRepo.markEventProcessedIfAbsent(evNoRule, "complaint.changed.v1", NOW))
        .thenReturn(true);
    when(metadata.getEnabledRules()).thenReturn(List.of());
    service.evaluateComplaint(new ComplaintEvent(evNoRule, zoneId, NOW, "c"));

    when(alertRepo.findPage(null, true, 0, 20)).thenReturn(List.of());
    when(alertRepo.count(null, true)).thenReturn(0L);
    assertThat(service.listPublicAlerts(-2, 0, true).size()).isEqualTo(20);
    assertThat(service.listOperatorAlerts(0, 999, null).size()).isEqualTo(20);

    UUID missingId = UUID.randomUUID();
    when(alertRepo.findById(missingId)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.acknowledge(missingId, "op", null))
        .isInstanceOf(AlertingDomainException.class)
        .extracting("httpStatus")
        .isEqualTo(404);
    assertThatThrownBy(() -> service.resolve(missingId, "op", "  "))
        .isInstanceOf(AlertingDomainException.class)
        .extracting("httpStatus")
        .isEqualTo(404);

    Alert resolved =
        new Alert(
            UUID.randomUUID(),
            AlertScopeType.ZONE,
            zoneId,
            null,
            zoneId,
            "Z1",
            "Zona 1",
            AlertRuleType.COMPLAINT_CLUSTER,
            AlertSeverity.CRITICAL,
            AlertStatus.RESOLVED,
            DerivedZoneStatus.OUT_OF_SERVICE,
            5.0,
            5.0,
            "msg",
            "pub",
            NOW,
            null,
            null,
            NOW,
            "op",
            NOW);
    when(alertRepo.findById(resolved.id())).thenReturn(Optional.of(resolved));
    assertThatThrownBy(() -> service.acknowledge(resolved.id(), "op", "c"))
        .isInstanceOf(AlertingDomainException.class)
        .extracting("httpStatus")
        .isEqualTo(409);
    assertThatThrownBy(() -> service.resolve(resolved.id(), "op", "c"))
        .isInstanceOf(AlertingDomainException.class)
        .extracting("httpStatus")
        .isEqualTo(409);
  }
}
