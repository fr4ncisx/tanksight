package ar.gob.santotome.tanksight.network.domain.model;

import java.time.Instant;
import java.util.UUID;

public record AlertRule(
    UUID id,
    AlertRuleType ruleType,
    UUID tankId,
    double thresholdValue,
    Integer windowMinutes,
    int confirmationReadings,
    AlertSeverity severity,
    boolean enabled,
    Instant createdAt,
    Instant updatedAt) {}
