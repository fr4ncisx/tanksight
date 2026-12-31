package ar.gob.santotome.tanksight.alerting.domain.service;

import ar.gob.santotome.tanksight.alerting.domain.model.AlertRuleConfig;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertRuleType;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.RuleEvaluationState;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.TankContext;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.TelemetrySampleEvent;
import ar.gob.santotome.tanksight.alerting.domain.model.DerivedZoneStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class AlertRuleEvaluator {

  private AlertRuleEvaluator() {}

  public record RuleCheckResult(
      boolean breached, double observedValue, double thresholdValue, String operatorMessage, String publicMessage) {}

  public record HysteresisTransition(
      RuleEvaluationState nextState, boolean shouldOpen, boolean shouldAutoResolve) {}

  public static Optional<AlertRuleConfig> resolveEffectiveRule(
      List<AlertRuleConfig> allRules, AlertRuleType ruleType, UUID tankId) {
    if (tankId != null) {
      Optional<AlertRuleConfig> override =
          allRules.stream()
              .filter(r -> r.enabled() && r.ruleType() == ruleType && tankId.equals(r.tankId()))
              .findFirst();
      if (override.isPresent()) {
        return override;
      }
    }
    return allRules.stream()
        .filter(r -> r.enabled() && r.ruleType() == ruleType && r.tankId() == null)
        .findFirst();
  }

  public static RuleCheckResult evaluateTelemetryRule(
      AlertRuleConfig rule, TelemetrySampleEvent sample, TankContext tank) {
    double threshold = rule.thresholdValue();
    return switch (rule.ruleType()) {
      case CRITICAL_LEVEL -> {
        boolean breached = sample.levelPct() < threshold;
        yield new RuleCheckResult(
            breached,
            round2(sample.levelPct()),
            threshold,
            "Tank " + sample.tankCode() + " level " + round2(sample.levelPct()) + "% below " + threshold + "%",
            "Servicio interrumpido o presión crítica detectada en la zona");
      }
      case LOW_ETA -> {
        boolean breached = sample.etaMinutes() != null && sample.etaMinutes() < threshold;
        double observed = sample.etaMinutes() != null ? round2(sample.etaMinutes()) : Double.POSITIVE_INFINITY;
        yield new RuleCheckResult(
            breached,
            Double.isFinite(observed) ? observed : -1.0,
            threshold,
            "Tank " + sample.tankCode() + " ETA " + (Double.isFinite(observed) ? observed + " min" : "infinite") + " below " + threshold + " min",
            "Riesgo de baja reserva hídrica en la zona");
      }
      case LOW_INFLOW -> {
        double baseline = tank != null ? tank.baselineInflowM3h() : 0.0;
        double pct = baseline > 0.0 ? round2((sample.inflowM3h() / baseline) * 100.0) : 100.0;
        boolean breached = baseline > 0.0 && pct < threshold;
        yield new RuleCheckResult(
            breached,
            pct,
            threshold,
            "Tank " + sample.tankCode() + " inflow " + pct + "% of baseline below " + threshold + "%",
            "Disminución del caudal de ingreso en la red de la zona");
      }
      case LOW_OUTFLOW -> {
        double baseline = tank != null ? tank.baselineOutflowM3h() : 0.0;
        double pct = baseline > 0.0 ? round2((sample.outflowM3h() / baseline) * 100.0) : 100.0;
        boolean breached = baseline > 0.0 && pct < threshold;
        yield new RuleCheckResult(
            breached,
            pct,
            threshold,
            "Tank " + sample.tankCode() + " outflow " + pct + "% of baseline below " + threshold + "%",
            "Interrupción de suministro detectada en la zona");
      }
      case COMPLAINT_CLUSTER ->
          new RuleCheckResult(false, 0.0, threshold, "Not applicable to telemetry", "");
    };
  }

  public static HysteresisTransition applyHysteresis(
      RuleEvaluationState current,
      boolean breached,
      int confirmationReadings,
      boolean hasActiveAlert,
      Instant now) {
    int required = Math.max(1, confirmationReadings);
    int nextBreaches = breached ? current.consecutiveBreaches() + 1 : 0;
    int nextNormals = breached ? 0 : current.consecutiveNormals() + 1;
    boolean shouldOpen = breached && !hasActiveAlert && nextBreaches >= required;
    boolean shouldAutoResolve = !breached && hasActiveAlert && nextNormals >= required;
    RuleEvaluationState next =
        new RuleEvaluationState(
            current.scopeType(),
            current.scopeId(),
            current.ruleType(),
            nextBreaches,
            nextNormals,
            now);
    return new HysteresisTransition(next, shouldOpen, shouldAutoResolve);
  }

  public static DerivedZoneStatus derivedZoneStatusFor(AlertRuleType ruleType) {
    return switch (ruleType) {
      case CRITICAL_LEVEL, LOW_OUTFLOW, COMPLAINT_CLUSTER -> DerivedZoneStatus.OUT_OF_SERVICE;
      case LOW_ETA, LOW_INFLOW -> DerivedZoneStatus.AT_RISK;
    };
  }

  private static double round2(double value) {
    return Math.round(value * 100.0) / 100.0;
  }
}
