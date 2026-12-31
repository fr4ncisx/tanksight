package ar.gob.santotome.tanksight.alerting.domain.model;

import java.time.Instant;
import java.util.UUID;

public record Alert(
    UUID id,
    AlertScopeType scopeType,
    UUID scopeId,
    String tankCode,
    UUID zoneId,
    String zoneCode,
    String zoneName,
    AlertRuleType ruleType,
    AlertSeverity severity,
    AlertStatus status,
    DerivedZoneStatus derivedZoneStatus,
    double observedValue,
    double thresholdValue,
    String message,
    String publicMessage,
    Instant openedAt,
    Instant acknowledgedAt,
    String acknowledgedBy,
    Instant resolvedAt,
    String resolvedBy,
    Instant updatedAt) {}
