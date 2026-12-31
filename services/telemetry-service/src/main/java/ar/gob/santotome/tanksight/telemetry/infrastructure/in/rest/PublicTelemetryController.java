package ar.gob.santotome.tanksight.telemetry.infrastructure.in.rest;

import ar.gob.santotome.tanksight.telemetry.application.port.TelemetryUseCase;
import ar.gob.santotome.tanksight.telemetry.application.query.TelemetryViews.PublicFlowMetricsView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/metrics")
public class PublicTelemetryController {

  private final TelemetryUseCase telemetryUseCase;

  public PublicTelemetryController(TelemetryUseCase telemetryUseCase) {
    this.telemetryUseCase = telemetryUseCase;
  }

  @GetMapping("/flow")
  public PublicFlowMetricsView getFlowMetrics(
      @RequestParam(defaultValue = "24h") String range) {
    return telemetryUseCase.getPublicFlowMetrics(range);
  }
}
