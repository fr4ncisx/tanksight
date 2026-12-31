package ar.gob.santotome.tanksight.identity.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record IdentityVerification(
    UUID id,
    String dni,
    String fullName,
    LocalDate birthDate,
    String customerNumber,
    String address,
    String zoneCode,
    String tokenHash,
    Instant expiresAt,
    Instant consumedAt) {}
