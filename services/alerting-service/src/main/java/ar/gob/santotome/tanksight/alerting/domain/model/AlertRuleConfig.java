package ar.gob.santotome.tanksight.alerting.domain.model;

import java.util.UUID;

public record AlertRuleConfig(
    UUID id,
    AlertRuleType ruleType,
    UUID tankId,
    double thresholdValue,
    Integer windowMinutes,
    int confirmationReadings,
    AlertSeverity severity,
    boolean enabled) {}
