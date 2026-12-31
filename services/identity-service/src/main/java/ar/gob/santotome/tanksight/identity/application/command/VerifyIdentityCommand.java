package ar.gob.santotome.tanksight.identity.application.command;

import java.time.LocalDate;

public record VerifyIdentityCommand(
    String dni, String fullName, LocalDate birthDate, String customerNumber, boolean provisional) {

  public VerifyIdentityCommand(
      String dni, String fullName, LocalDate birthDate, String customerNumber) {
    this(dni, fullName, birthDate, customerNumber, false);
  }
}
