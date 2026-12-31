package ar.gob.santotome.tanksight.alerting.domain.model;

import java.time.Instant;
import java.util.UUID;

public record AlertingContextModels() {

  public record TankContext(
      UUID id, String code, double baselineInflowM3h, double baselineOutflowM3h) {}

  public record ZoneContext(UUID id, String code, String name, UUID tankId) {}

  public record TelemetrySampleEvent(
      UUID eventId,
      UUID tankId,
      String tankCode,
      Instant sampledAt,
      double inflowM3h,
      double outflowM3h,
      double levelPct,
      Double etaMinutes,
      String correlationId) {}

  public record ComplaintEvent(
      UUID eventId, UUID zoneId, Instant occurredAt, String correlationId) {}

  public record RuleEvaluationState(
      AlertScopeType scopeType,
      UUID scopeId,
      AlertRuleType ruleType,
      int consecutiveBreaches,
      int consecutiveNormals,
      Instant updatedAt) {}

  public record AlertOutboxRecord(
      UUID id,
      String topic,
      String eventKey,
      String eventType,
      String correlationId,
      String payloadJson,
      Instant createdAt,
      Instant publishedAt) {}
}
