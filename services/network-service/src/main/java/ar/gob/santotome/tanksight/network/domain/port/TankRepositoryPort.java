package ar.gob.santotome.tanksight.network.domain.port;

import ar.gob.santotome.tanksight.network.domain.model.Tank;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TankRepositoryPort {

  Tank save(Tank tank);

  Tank update(Tank tank);

  Optional<Tank> findById(UUID id);

  Optional<Tank> findByCode(String code);

  List<Tank> findPage(int offset, int limit);

  List<Tank> findAllActive();

  long count();
}
