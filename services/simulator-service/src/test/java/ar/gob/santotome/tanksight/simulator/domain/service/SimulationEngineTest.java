package ar.gob.santotome.tanksight.simulator.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import ar.gob.santotome.tanksight.simulator.domain.model.SimulatedReading;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulatedTankConfig;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulationScenario;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SimulationEngineTest {

  private final SimulatedTankConfig north =
      new SimulatedTankConfig(UUID.randomUUID(), "CIST-NORTE", 6.0, 1200.0, 100.0, 90.0, true);
  private final SimulatedTankConfig south =
      new SimulatedTankConfig(UUID.randomUUID(), "CIST-SUR", 5.0, 800.0, 80.0, 75.0, true);
  private final SimulatedTankConfig inactive =
      new SimulatedTankConfig(UUID.randomUUID(), "OLD-TANK", 4.0, 400.0, 50.0, 50.0, false);

  @Test
  void appliesTargetedScenarioOnlyToMatchingTankAndSkipsInactive() {
    SimulationEngine engine = new SimulationEngine(5000);
    engine.setScenario(SimulationScenario.TANK_DRAIN, "cist-norte");
    Instant now = Instant.parse("2026-12-25T12:00:00Z");

    List<SimulatedReading> readings = engine.generateTick(List.of(north, south, inactive), now);

    assertThat(readings).hasSize(2);
    SimulatedReading northReading = readings.get(0);
    SimulatedReading southReading = readings.get(1);
    assertThat(northReading.source()).isEqualTo("simulator:tank_drain");
    assertThat(northReading.outflowM3h()).isGreaterThan(northReading.inflowM3h());
    assertThat(southReading.source()).isEqualTo("simulator:normal");
    assertThat(engine.currentState().totalTicksExecuted()).isEqualTo(1);
    assertThat(engine.currentState().lastTickAt()).isEqualTo(now);
  }

  @Test
  void coversAllScenariosAndClampsLevelsAndResetsNullScenarioToNormal() {
    SimulationEngine engine = new SimulationEngine(5000);
    Instant now = Instant.parse("2026-12-25T12:00:00Z");

    engine.setScenario(null, "  ");
    assertThat(engine.currentState().scenario()).isEqualTo(SimulationScenario.NORMAL);
    assertThat(engine.currentState().targetTankCode()).isNull();

    for (SimulationScenario scenario : SimulationScenario.values()) {
      engine.setScenario(scenario, null);
      List<SimulatedReading> readings = engine.generateTick(List.of(north), now);
      assertThat(readings).hasSize(1);
      assertThat(readings.get(0).levelMeters()).isBetween(0.0, north.maxHeightMeters());
      assertThat(readings.get(0).inflowM3h()).isGreaterThanOrEqualTo(0.0);
      assertThat(readings.get(0).outflowM3h()).isGreaterThanOrEqualTo(0.0);
      assertThat(readings.get(0).source()).isEqualTo("simulator:" + scenario.name().toLowerCase());
    }
  }
}
