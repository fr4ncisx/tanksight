package ar.gob.santotome.tanksight.identity.infrastructure.out.mock;

import ar.gob.santotome.tanksight.identity.domain.model.RenaperPerson;
import ar.gob.santotome.tanksight.identity.domain.port.IdentityVerificationPort;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "tanksight.identity.mock", name = "enabled", havingValue = "true")
public class RenaperMockAdapter implements IdentityVerificationPort {

  private final Map<String, RenaperPerson> byDni;

  public RenaperMockAdapter(IdentitySeedLoader seedLoader) {
    this.byDni =
        seedLoader.load().renaperRecords().stream()
            .map(r -> new RenaperPerson(r.dni(), r.fullName(), r.birthDate(), r.alive()))
            .collect(Collectors.toUnmodifiableMap(RenaperPerson::dni, Function.identity()));
  }

  @Override
  public Optional<RenaperPerson> lookupByDni(String dni) {
    return Optional.ofNullable(byDni.get(dni));
  }
}
