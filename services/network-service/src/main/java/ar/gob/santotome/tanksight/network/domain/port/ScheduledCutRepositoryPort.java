package ar.gob.santotome.tanksight.network.domain.port;

import ar.gob.santotome.tanksight.network.domain.model.ScheduledCut;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ScheduledCutRepositoryPort {

  ScheduledCut save(ScheduledCut cut);

  ScheduledCut update(ScheduledCut cut);

  Optional<ScheduledCut> findById(UUID id);

  List<ScheduledCut> findPage(int offset, int limit, boolean activeOnly, Instant now);

  List<ScheduledCut> findAllActive(Instant now);

  long count(boolean activeOnly, Instant now);
}
