package ar.gob.santotome.tanksight.simulator.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ar.gob.santotome.tanksight.simulator.domain.model.SimulatedTankConfig;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulationScenario;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulatorState;
import ar.gob.santotome.tanksight.simulator.domain.port.TankCatalogClientPort;
import ar.gob.santotome.tanksight.simulator.domain.port.TelemetryClientPort;
import ar.gob.santotome.tanksight.simulator.domain.service.SimulationEngine;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SimulatorApplicationServiceTest {

  private final TankCatalogClientPort catalog = mock(TankCatalogClientPort.class);
  private final TelemetryClientPort telemetry = mock(TelemetryClientPort.class);
  private final Clock clock = Clock.fixed(Instant.parse("2026-12-25T12:00:00Z"), ZoneOffset.UTC);
  private final SimulatorApplicationService service =
      new SimulatorApplicationService(new SimulationEngine(5000), catalog, telemetry, clock);

  @Test
  void returnsZeroWhenNoActiveTanksAvailable() {
    when(catalog.fetchActiveTanks()).thenReturn(List.of());

    int sent = service.executeTick("corr-1");

    assertThat(sent).isZero();
    verifyNoInteractions(telemetry);
  }

  @Test
  void sendsReadingsWithExplicitOrGeneratedCorrelationIdAndTracksState() {
    UUID id = UUID.randomUUID();
    when(catalog.fetchActiveTanks())
        .thenReturn(List.of(new SimulatedTankConfig(id, "CIST-NORTE", 6.0, 1200.0, 100.0, 90.0, true)));

    SimulatorState updated = service.setScenario(SimulationScenario.INFLOW_DROP, " cist-norte ");
    assertThat(updated.scenario()).isEqualTo(SimulationScenario.INFLOW_DROP);
    assertThat(updated.targetTankCode()).isEqualTo("CIST-NORTE");

    int sentExplicit = service.executeTick("  corr-abc  ");
    assertThat(sentExplicit).isEqualTo(1);
    verify(telemetry).sendReading(any(), eq("corr-abc"));

    int sentGenerated = service.executeTick("   ");
    assertThat(sentGenerated).isEqualTo(1);
    verify(telemetry).sendReading(any(), org.mockito.ArgumentMatchers.startsWith("sim-"));

    int sentNull = service.executeTick(null);
    assertThat(sentNull).isEqualTo(1);
    assertThat(service.getState().totalTicksExecuted()).isEqualTo(3);
  }
}
