package ar.gob.santotome.tanksight.telemetry.infrastructure.in.rest;

import ar.gob.santotome.tanksight.telemetry.application.port.TelemetryUseCase;
import ar.gob.santotome.tanksight.telemetry.application.query.TelemetryViews.FlowMetricsView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/operator/metrics")
public class OperatorMetricsController {

  private final TelemetryUseCase telemetryUseCase;

  public OperatorMetricsController(TelemetryUseCase telemetryUseCase) {
    this.telemetryUseCase = telemetryUseCase;
  }

  @GetMapping("/flow")
  public FlowMetricsView getFlowMetrics(@RequestParam(defaultValue = "24h") String range) {
    return telemetryUseCase.getFlowMetrics(range);
  }
}
