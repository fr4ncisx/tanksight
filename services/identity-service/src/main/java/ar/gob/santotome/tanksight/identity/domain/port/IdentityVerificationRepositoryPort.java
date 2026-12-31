package ar.gob.santotome.tanksight.identity.domain.port;

import ar.gob.santotome.tanksight.identity.domain.model.IdentityVerification;
import java.time.Instant;
import java.util.Optional;

public interface IdentityVerificationRepositoryPort {

  void save(IdentityVerification verification);

  Optional<IdentityVerification> consumeByTokenHash(String tokenHash, Instant now);
}
