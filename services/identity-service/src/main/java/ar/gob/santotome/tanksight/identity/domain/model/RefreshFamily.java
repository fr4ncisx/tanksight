package ar.gob.santotome.tanksight.identity.domain.model;

import java.time.Instant;
import java.util.UUID;

public record RefreshFamily(
    String familyId, UUID userId, String currentTokenId, boolean active, Instant expiresAt) {}
