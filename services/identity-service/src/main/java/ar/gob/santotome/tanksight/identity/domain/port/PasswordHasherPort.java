package ar.gob.santotome.tanksight.identity.domain.port;

public interface PasswordHasherPort {

  String hash(String rawPassword);

  boolean matches(String rawPassword, String encodedHash);
}
