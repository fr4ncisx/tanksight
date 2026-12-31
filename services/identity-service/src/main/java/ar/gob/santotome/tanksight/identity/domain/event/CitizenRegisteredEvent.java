package ar.gob.santotome.tanksight.identity.domain.event;

import java.time.Instant;
import java.util.UUID;

public record CitizenRegisteredEvent(UUID userId, String zoneCode, Instant occurredAt) {}
