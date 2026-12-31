package ar.gob.santotome.tanksight.simulator.domain.port;

import ar.gob.santotome.tanksight.simulator.domain.model.SimulatedTankConfig;
import java.util.List;

public interface TankCatalogClientPort {

  List<SimulatedTankConfig> fetchActiveTanks();
}
