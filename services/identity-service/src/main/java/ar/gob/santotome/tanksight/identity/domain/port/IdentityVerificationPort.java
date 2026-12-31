package ar.gob.santotome.tanksight.identity.domain.port;

import ar.gob.santotome.tanksight.identity.domain.model.RenaperPerson;
import java.util.Optional;

public interface IdentityVerificationPort {

  Optional<RenaperPerson> lookupByDni(String dni);
}
