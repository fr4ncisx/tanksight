package ar.gob.santotome.tanksight.identity.domain.model;

import java.time.Instant;

public record TokenPair(
    String accessToken,
    String accessJti,
    Instant accessExpiresAt,
    String refreshToken,
    String refreshJti,
    String familyId,
    Instant refreshExpiresAt) {}
