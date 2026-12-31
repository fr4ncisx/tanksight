package ar.gob.santotome.tanksight.network.domain.event;

import java.util.UUID;

public record NetworkChangedEventData(
    String entityType, UUID entityId, String action, UUID tankId, UUID zoneId) {}
