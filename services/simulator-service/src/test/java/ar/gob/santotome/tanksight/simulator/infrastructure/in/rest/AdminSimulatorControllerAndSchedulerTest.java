package ar.gob.santotome.tanksight.simulator.infrastructure.in.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ar.gob.santotome.tanksight.simulator.application.port.ScenarioControlUseCase;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulationScenario;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulatorState;
import ar.gob.santotome.tanksight.simulator.infrastructure.config.SimulatorProperties;
import ar.gob.santotome.tanksight.simulator.infrastructure.in.scheduler.SimulationScheduler;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.yaml.snakeyaml.Yaml;

class AdminSimulatorControllerAndSchedulerTest {

  private final ScenarioControlUseCase useCase = mock(ScenarioControlUseCase.class);
  private final MockMvc mockMvc =
      MockMvcBuilders.standaloneSetup(new AdminSimulatorController(useCase)).build();

  @Test
  @SuppressWarnings("unchecked")
  void exposesScenarioEndpointsMatchingOpenApiContract() throws Exception {
    SimulatorState state =
        new SimulatorState(
            SimulationScenario.TANK_DRAIN,
            "CIST-NORTE",
            5000,
            4,
            Instant.parse("2026-12-25T12:00:00Z"));
    when(useCase.getState()).thenReturn(state);
    when(useCase.setScenario(SimulationScenario.TANK_DRAIN, "CIST-NORTE")).thenReturn(state);
    when(useCase.executeTick("corr-1")).thenReturn(6);

    mockMvc
        .perform(get("/api/v1/admin/simulator/scenarios"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.scenario").value("TANK_DRAIN"))
        .andExpect(jsonPath("$.targetTankCode").value("CIST-NORTE"));

    mockMvc
        .perform(
            post("/api/v1/admin/simulator/scenarios")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"scenario\":\"TANK_DRAIN\",\"targetTankCode\":\"CIST-NORTE\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalTicksExecuted").value(4));

    mockMvc
        .perform(post("/api/v1/admin/simulator/tick").header("X-Correlation-Id", "corr-1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.samplesSent").value(6))
        .andExpect(jsonPath("$.state.scenario").value("TANK_DRAIN"));

    Map<String, Object> spec = loadOpenApi("contracts/openapi/simulator-service.v1.yaml");
    Map<String, Object> paths = (Map<String, Object>) spec.get("paths");
    assertThat(paths)
        .containsKeys("/api/v1/admin/simulator/scenarios", "/api/v1/admin/simulator/tick");
  }

  @Test
  void schedulerRunsOnlyWhenEnabled() {
    SimulatorProperties disabled =
        new SimulatorProperties(
            "TS_ACCESS",
            "XSRF-TOKEN",
            "iss",
            "aud",
            "p",
            "http://net",
            "http://tel",
            5000,
            false,
            3000,
            "test-internal-service-token-at-least-32-bytes");
    new SimulationScheduler(useCase, disabled).runTick();
    verify(useCase, org.mockito.Mockito.never()).executeTick(null);

    SimulatorProperties enabled =
        new SimulatorProperties(
            "TS_ACCESS",
            "XSRF-TOKEN",
            "iss",
            "aud",
            "p",
            "http://net",
            "http://tel",
            5000,
            true,
            3000,
            "test-internal-service-token-at-least-32-bytes");
    new SimulationScheduler(useCase, enabled).runTick();
    verify(useCase).executeTick(null);
  }

  private static Map<String, Object> loadOpenApi(String relativePath) throws IOException {
    Path candidate = Path.of("../../", relativePath);
    return new Yaml().load(Files.readString(candidate));
  }
}
