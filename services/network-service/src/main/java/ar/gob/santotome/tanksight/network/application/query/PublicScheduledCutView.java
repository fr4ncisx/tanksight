package ar.gob.santotome.tanksight.network.application.query;

import ar.gob.santotome.tanksight.network.domain.model.ScheduledCutStatus;
import java.time.Instant;
import java.util.UUID;

public record PublicScheduledCutView(
    UUID id,
    UUID zoneId,
    String zoneCode,
    String zoneName,
    Instant startsAt,
    Instant endsAt,
    String reason,
    ScheduledCutStatus status) {}
