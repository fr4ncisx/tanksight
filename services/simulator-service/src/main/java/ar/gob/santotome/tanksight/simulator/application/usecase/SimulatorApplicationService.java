package ar.gob.santotome.tanksight.simulator.application.usecase;

import ar.gob.santotome.tanksight.simulator.application.port.ScenarioControlUseCase;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulatedReading;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulatedTankConfig;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulationScenario;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulatorState;
import ar.gob.santotome.tanksight.simulator.domain.port.TankCatalogClientPort;
import ar.gob.santotome.tanksight.simulator.domain.port.TelemetryClientPort;
import ar.gob.santotome.tanksight.simulator.domain.service.SimulationEngine;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class SimulatorApplicationService implements ScenarioControlUseCase {

  private final SimulationEngine engine;
  private final TankCatalogClientPort tankCatalogClient;
  private final TelemetryClientPort telemetryClient;
  private final Clock clock;

  public SimulatorApplicationService(
      SimulationEngine engine,
      TankCatalogClientPort tankCatalogClient,
      TelemetryClientPort telemetryClient,
      Clock clock) {
    this.engine = engine;
    this.tankCatalogClient = tankCatalogClient;
    this.telemetryClient = telemetryClient;
    this.clock = clock;
  }

  @Override
  public SimulatorState getState() {
    return engine.currentState();
  }

  @Override
  public SimulatorState setScenario(SimulationScenario scenario, String targetTankCode) {
    return engine.setScenario(scenario, targetTankCode);
  }

  @Override
  public int executeTick(String correlationId) {
    List<SimulatedTankConfig> tanks = tankCatalogClient.fetchActiveTanks();
    if (tanks.isEmpty()) {
      return 0;
    }
    String corr =
        (correlationId == null || correlationId.isBlank())
            ? "sim-" + UUID.randomUUID()
            : correlationId.trim();
    List<SimulatedReading> readings = engine.generateTick(tanks, Instant.now(clock));
    int sent = 0;
    for (SimulatedReading reading : readings) {
      telemetryClient.sendReading(reading, corr);
      sent++;
    }
    return sent;
  }
}
