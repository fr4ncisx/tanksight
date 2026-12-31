package ar.gob.santotome.tanksight.alerting.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import ar.gob.santotome.tanksight.alerting.domain.model.AlertRuleConfig;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertRuleType;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertScopeType;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertSeverity;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.RuleEvaluationState;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.TankContext;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.TelemetrySampleEvent;
import ar.gob.santotome.tanksight.alerting.domain.model.DerivedZoneStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AlertRuleEvaluatorTest {

  private static final Instant NOW = Instant.parse("2026-12-25T12:00:00Z");

  @Test
  void prefersTankOverrideOverGlobalRuleAndIgnoresDisabledRules() {
    UUID tankId = UUID.randomUUID();
    AlertRuleConfig global =
        new AlertRuleConfig(UUID.randomUUID(), AlertRuleType.CRITICAL_LEVEL, null, 20.0, null, 2, AlertSeverity.CRITICAL, true);
    AlertRuleConfig disabledOverride =
        new AlertRuleConfig(UUID.randomUUID(), AlertRuleType.CRITICAL_LEVEL, tankId, 5.0, null, 1, AlertSeverity.CRITICAL, false);
    AlertRuleConfig activeOverride =
        new AlertRuleConfig(UUID.randomUUID(), AlertRuleType.CRITICAL_LEVEL, tankId, 30.0, null, 3, AlertSeverity.WARNING, true);

    assertThat(AlertRuleEvaluator.resolveEffectiveRule(List.of(global, disabledOverride), AlertRuleType.CRITICAL_LEVEL, tankId))
        .contains(global);
    assertThat(AlertRuleEvaluator.resolveEffectiveRule(List.of(global, activeOverride), AlertRuleType.CRITICAL_LEVEL, tankId))
        .contains(activeOverride);
    assertThat(AlertRuleEvaluator.resolveEffectiveRule(List.of(global), AlertRuleType.LOW_ETA, null))
        .isEmpty();
  }

  @Test
  void evaluatesAllFiveRuleTypesAndZeroBaselineEdgeCases() {
    UUID tankId = UUID.randomUUID();
    TankContext tank = new TankContext(tankId, "CIST-1", 100.0, 200.0);
    TankContext zeroTank = new TankContext(tankId, "CIST-0", 0.0, 0.0);
    TelemetrySampleEvent sample =
        new TelemetrySampleEvent(UUID.randomUUID(), tankId, "CIST-1", NOW, 30.0, 50.0, 15.0, 45.0, "c1");
    TelemetrySampleEvent infiniteEta =
        new TelemetrySampleEvent(UUID.randomUUID(), tankId, "CIST-1", NOW, 100.0, 80.0, 80.0, null, "c2");

    assertThat(
            AlertRuleEvaluator.evaluateTelemetryRule(
                rule(AlertRuleType.CRITICAL_LEVEL, 20.0), sample, tank).breached())
        .isTrue();
    assertThat(
            AlertRuleEvaluator.evaluateTelemetryRule(
                rule(AlertRuleType.LOW_ETA, 60.0), sample, tank).breached())
        .isTrue();
    assertThat(
            AlertRuleEvaluator.evaluateTelemetryRule(
                rule(AlertRuleType.LOW_ETA, 60.0), infiniteEta, tank).breached())
        .isFalse();
    assertThat(
            AlertRuleEvaluator.evaluateTelemetryRule(
                rule(AlertRuleType.LOW_INFLOW, 50.0), sample, tank).breached())
        .isTrue();
    assertThat(
            AlertRuleEvaluator.evaluateTelemetryRule(
                rule(AlertRuleType.LOW_INFLOW, 50.0), sample, zeroTank).breached())
        .isFalse();
    assertThat(
            AlertRuleEvaluator.evaluateTelemetryRule(
                rule(AlertRuleType.LOW_OUTFLOW, 50.0), sample, tank).breached())
        .isTrue();
    assertThat(
            AlertRuleEvaluator.evaluateTelemetryRule(
                rule(AlertRuleType.LOW_OUTFLOW, 50.0), sample, null).breached())
        .isFalse();
    assertThat(
            AlertRuleEvaluator.evaluateTelemetryRule(
                rule(AlertRuleType.COMPLAINT_CLUSTER, 5.0), sample, tank).breached())
        .isFalse();

    assertThat(AlertRuleEvaluator.derivedZoneStatusFor(AlertRuleType.CRITICAL_LEVEL))
        .isEqualTo(DerivedZoneStatus.OUT_OF_SERVICE);
    assertThat(AlertRuleEvaluator.derivedZoneStatusFor(AlertRuleType.LOW_OUTFLOW))
        .isEqualTo(DerivedZoneStatus.OUT_OF_SERVICE);
    assertThat(AlertRuleEvaluator.derivedZoneStatusFor(AlertRuleType.COMPLAINT_CLUSTER))
        .isEqualTo(DerivedZoneStatus.OUT_OF_SERVICE);
    assertThat(AlertRuleEvaluator.derivedZoneStatusFor(AlertRuleType.LOW_ETA))
        .isEqualTo(DerivedZoneStatus.AT_RISK);
    assertThat(AlertRuleEvaluator.derivedZoneStatusFor(AlertRuleType.LOW_INFLOW))
        .isEqualTo(DerivedZoneStatus.AT_RISK);
  }

  @Test
  void appliesHysteresisOpenAndAutoResolveWithoutFlapping() {
    UUID scopeId = UUID.randomUUID();
    RuleEvaluationState s0 =
        new RuleEvaluationState(AlertScopeType.TANK, scopeId, AlertRuleType.CRITICAL_LEVEL, 0, 0, NOW);

    var t1 = AlertRuleEvaluator.applyHysteresis(s0, true, 2, false, NOW);
    assertThat(t1.shouldOpen()).isFalse();
    var t2 = AlertRuleEvaluator.applyHysteresis(t1.nextState(), true, 2, false, NOW);
    assertThat(t2.shouldOpen()).isTrue();
    var t3 = AlertRuleEvaluator.applyHysteresis(t2.nextState(), false, 2, true, NOW);
    assertThat(t3.shouldAutoResolve()).isFalse();
    var t4 = AlertRuleEvaluator.applyHysteresis(t3.nextState(), false, 2, true, NOW);
    assertThat(t4.shouldAutoResolve()).isTrue();
    var t5 = AlertRuleEvaluator.applyHysteresis(s0, true, 0, true, NOW);
    assertThat(t5.shouldOpen()).isFalse();
    var t6 = AlertRuleEvaluator.applyHysteresis(s0, false, 1, false, NOW);
    assertThat(t6.shouldAutoResolve()).isFalse();
  }

  private static AlertRuleConfig rule(AlertRuleType type, double threshold) {
    return new AlertRuleConfig(
        UUID.randomUUID(), type, null, threshold, 30, 2, AlertSeverity.WARNING, true);
  }
}
