package ar.gob.santotome.tanksight.network.domain.model;

import java.time.Instant;
import java.util.UUID;

public record ScheduledCut(
    UUID id,
    UUID zoneId,
    String zoneCode,
    String zoneName,
    Instant startsAt,
    Instant endsAt,
    String reason,
    ScheduledCutStatus status,
    Instant createdAt,
    Instant updatedAt) {

  public ScheduledCutStatus effectiveStatus(Instant now) {
    if (status == ScheduledCutStatus.CANCELLED) {
      return ScheduledCutStatus.CANCELLED;
    }
    if (now.isBefore(startsAt)) {
      return ScheduledCutStatus.SCHEDULED;
    }
    if (!now.isAfter(endsAt)) {
      return ScheduledCutStatus.ACTIVE;
    }
    return ScheduledCutStatus.COMPLETED;
  }
}
