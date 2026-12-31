package ar.gob.santotome.tanksight.simulator.infrastructure.in.scheduler;

import ar.gob.santotome.tanksight.simulator.application.port.ScenarioControlUseCase;
import ar.gob.santotome.tanksight.simulator.infrastructure.config.SimulatorProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SimulationScheduler {

  private final ScenarioControlUseCase scenarioControl;
  private final SimulatorProperties properties;

  public SimulationScheduler(
      ScenarioControlUseCase scenarioControl, SimulatorProperties properties) {
    this.scenarioControl = scenarioControl;
    this.properties = properties;
  }

  @Scheduled(fixedDelayString = "${tanksight.simulator.tick-ms}")
  public void runTick() {
    if (!properties.schedulerEnabled()) {
      return;
    }
    scenarioControl.executeTick(null);
  }
}
