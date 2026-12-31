package ar.gob.santotome.tanksight.identity.infrastructure.out.security;

import ar.gob.santotome.tanksight.identity.domain.port.PasswordHasherPort;
import ar.gob.santotome.tanksight.identity.infrastructure.config.IdentityProperties;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class Argon2PasswordHasherAdapter implements PasswordHasherPort {

  private final Argon2PasswordEncoder encoder;

  public Argon2PasswordHasherAdapter(IdentityProperties properties) {
    IdentityProperties.Argon2Config cfg = properties.argon2();
    this.encoder =
        new Argon2PasswordEncoder(
            cfg.saltLength(),
            cfg.hashLength(),
            cfg.parallelism(),
            cfg.memoryKb(),
            cfg.iterations());
  }

  @Override
  public String hash(String rawPassword) {
    return encoder.encode(rawPassword);
  }

  @Override
  public boolean matches(String rawPassword, String encodedHash) {
    return encoder.matches(rawPassword, encodedHash);
  }
}
