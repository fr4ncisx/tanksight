package ar.gob.santotome.tanksight.network.domain.port;

import ar.gob.santotome.tanksight.network.domain.model.Zone;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ZoneRepositoryPort {

  Zone save(Zone zone);

  Zone update(Zone zone);

  Optional<Zone> findById(UUID id);

  Optional<Zone> findByCode(String code);

  List<Zone> findPage(int offset, int limit);

  List<Zone> findAllActive();

  long count();
}
