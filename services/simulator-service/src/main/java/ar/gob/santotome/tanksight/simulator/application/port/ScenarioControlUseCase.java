package ar.gob.santotome.tanksight.simulator.application.port;

import ar.gob.santotome.tanksight.simulator.domain.model.SimulationScenario;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulatorState;

public interface ScenarioControlUseCase {

  SimulatorState getState();

  SimulatorState setScenario(SimulationScenario scenario, String targetTankCode);

  int executeTick(String correlationId);
}
