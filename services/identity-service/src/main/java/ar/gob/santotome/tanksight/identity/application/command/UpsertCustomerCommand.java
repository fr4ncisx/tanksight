package ar.gob.santotome.tanksight.identity.application.command;

public record UpsertCustomerCommand(
    String customerNumber,
    String dni,
    String fullName,
    String address,
    String zoneCode,
    boolean active) {}
