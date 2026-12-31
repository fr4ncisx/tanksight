package ar.gob.santotome.tanksight.simulator.infrastructure.in.rest;

import ar.gob.santotome.tanksight.simulator.application.port.ScenarioControlUseCase;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulationScenario;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulatorState;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/simulator")
public class AdminSimulatorController {

  private final ScenarioControlUseCase scenarioControl;

  public AdminSimulatorController(ScenarioControlUseCase scenarioControl) {
    this.scenarioControl = scenarioControl;
  }

  @GetMapping("/scenarios")
  public SimulatorState getState() {
    return scenarioControl.getState();
  }

  @PostMapping("/scenarios")
  public SimulatorState setScenario(@Valid @RequestBody SetScenarioRequest request) {
    return scenarioControl.setScenario(request.scenario(), request.targetTankCode());
  }

  @PostMapping("/tick")
  public Map<String, Object> triggerTick(
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    int samplesSent = scenarioControl.executeTick(correlationId);
    return Map.of("samplesSent", samplesSent, "state", scenarioControl.getState());
  }

  public record SetScenarioRequest(
      @NotNull SimulationScenario scenario, String targetTankCode) {}
}
