package ar.gob.santotome.tanksight.identity.application.query;

public record CustomerLookupView(
    String status,
    String firstName,
    String lastName,
    String dni,
    String streetName,
    String streetNumber,
    String sectorCode) {}
