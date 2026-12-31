package ar.gob.santotome.tanksight.identity.domain.model;

import java.time.Instant;
import java.time.LocalDate;

public record CitizenRegistrationProfile(
    String firstName,
    String lastName,
    LocalDate birthDate,
    String phone,
    ContactChannel preferredContactChannel,
    String streetName,
    String streetNumber,
    String apartment,
    String sectorCode,
    SupplyRelationship supplyRelationship,
    ConnectionType connectionType,
    Instant termsAcceptedAt,
    Instant truthDeclaredAt,
    boolean alertsOptIn) {}
