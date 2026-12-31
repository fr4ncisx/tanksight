package ar.gob.santotome.tanksight.network.domain.port;

import ar.gob.santotome.tanksight.network.domain.model.SupplySource;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SupplySourceRepositoryPort {

  SupplySource save(SupplySource source);

  SupplySource update(SupplySource source);

  Optional<SupplySource> findById(UUID id);

  Optional<SupplySource> findByCode(String code);

  List<SupplySource> findPage(int offset, int limit);

  long count();
}
