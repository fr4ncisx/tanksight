package ar.gob.santotome.tanksight.identity.application.command;

import ar.gob.santotome.tanksight.identity.domain.model.ConnectionType;
import ar.gob.santotome.tanksight.identity.domain.model.ContactChannel;
import ar.gob.santotome.tanksight.identity.domain.model.SupplyRelationship;

public record RegisterCitizenCommand(
    String verificationToken,
    String email,
    String password,
    String firstName,
    String lastName,
    String phone,
    ContactChannel preferredContactChannel,
    String streetName,
    String streetNumber,
    String apartment,
    String sectorCode,
    SupplyRelationship supplyRelationship,
    ConnectionType connectionType,
    boolean termsAccepted,
    boolean truthDeclared,
    boolean alertsOptIn,
    boolean useVerifiedProfile) {

  public RegisterCitizenCommand(
      String verificationToken,
      String email,
      String password,
      String firstName,
      String lastName,
      String phone,
      ContactChannel preferredContactChannel,
      String streetName,
      String streetNumber,
      String apartment,
      String sectorCode,
      SupplyRelationship supplyRelationship,
      ConnectionType connectionType,
      boolean termsAccepted,
      boolean truthDeclared,
      boolean alertsOptIn) {
    this(
        verificationToken,
        email,
        password,
        firstName,
        lastName,
        phone,
        preferredContactChannel,
        streetName,
        streetNumber,
        apartment,
        sectorCode,
        supplyRelationship,
        connectionType,
        termsAccepted,
        truthDeclared,
        alertsOptIn,
        false);
  }
}
