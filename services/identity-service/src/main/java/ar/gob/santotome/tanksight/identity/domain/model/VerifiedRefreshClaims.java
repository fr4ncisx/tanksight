package ar.gob.santotome.tanksight.identity.domain.model;

import java.time.Instant;
import java.util.UUID;

public record VerifiedRefreshClaims(
    UUID userId, String familyId, String tokenId, Instant expiresAt) {}
