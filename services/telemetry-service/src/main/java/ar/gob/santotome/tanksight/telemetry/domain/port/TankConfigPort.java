package ar.gob.santotome.tanksight.telemetry.domain.port;

import ar.gob.santotome.tanksight.telemetry.domain.model.TankSpec;
import java.util.Optional;
import java.util.UUID;

public interface TankConfigPort {

  Optional<TankSpec> findById(UUID tankId);

  void invalidateCache();
}
