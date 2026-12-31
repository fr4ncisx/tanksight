package ar.gob.santotome.tanksight.realtime.domain.model;

public enum ServiceCondition {
  NORMAL_PRESSURE,
  LOW_PRESSURE,
  SUPPLY_OUTAGE,
  SCHEDULED_CUT,
  EXTERNAL_FAULT,
  OTHER_FAULT
}
