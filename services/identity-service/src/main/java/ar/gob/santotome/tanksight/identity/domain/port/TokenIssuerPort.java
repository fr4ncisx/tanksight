package ar.gob.santotome.tanksight.identity.domain.port;

import ar.gob.santotome.tanksight.identity.domain.model.TokenPair;
import ar.gob.santotome.tanksight.identity.domain.model.User;
import ar.gob.santotome.tanksight.identity.domain.model.VerifiedRefreshClaims;
import java.util.Map;
import java.util.Optional;

public interface TokenIssuerPort {

  TokenPair issuePair(User user, String familyId);

  Optional<VerifiedRefreshClaims> parseAndVerifyRefreshToken(String rawRefreshToken);

  Map<String, Object> publicJwks();
}
