package ar.gob.santotome.tanksight.identity.infrastructure.out.mock;

import java.time.LocalDate;
import java.util.List;

public record IdentitySeedFile(
    List<RenaperSeedRecord> renaperRecords,
    List<CustomerSeedRecord> customerRegistry,
    List<DemoAccountSeedRecord> demoAccounts) {

  public record RenaperSeedRecord(String dni, String fullName, LocalDate birthDate, boolean alive) {}

  public record CustomerSeedRecord(
      String customerNumber,
      String dni,
      String fullName,
      String address,
      String zoneCode,
      boolean active) {}

  public record DemoAccountSeedRecord(
      String email,
      String dni,
      String customerNumber,
      String fullName,
      List<String> roles,
      String passwordEnvKey) {}
}
