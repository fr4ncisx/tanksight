package ar.gob.santotome.tanksight.identity.application.query;

import java.time.Instant;

public record VerificationResultView(String verificationToken, Instant expiresAt) {}
