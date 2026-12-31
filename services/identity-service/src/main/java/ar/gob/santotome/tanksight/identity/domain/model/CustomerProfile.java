package ar.gob.santotome.tanksight.identity.domain.model;

public record CustomerProfile(
    String customerNumber,
    String dni,
    String fullName,
    String address,
    String zoneCode,
    boolean active) {}
