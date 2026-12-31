package ar.gob.santotome.tanksight.identity.domain.port;

import ar.gob.santotome.tanksight.identity.domain.model.RefreshFamily;
import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenStorePort {

  void saveFamily(RefreshFamily family);

  Optional<RefreshFamily> findFamily(String familyId);

  void revokeFamily(String familyId);

  void addAccessToDenylist(String accessJti, Instant expiresAt);

  boolean isAccessRevoked(String accessJti);
}
