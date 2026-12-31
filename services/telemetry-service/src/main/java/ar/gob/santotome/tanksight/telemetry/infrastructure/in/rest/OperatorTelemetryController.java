package ar.gob.santotome.tanksight.telemetry.infrastructure.in.rest;

import ar.gob.santotome.tanksight.telemetry.application.port.TelemetryUseCase;
import ar.gob.santotome.tanksight.telemetry.application.query.TelemetryViews.PagedHistoryView;
import ar.gob.santotome.tanksight.telemetry.domain.model.TelemetryReading;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/operator/telemetry")
public class OperatorTelemetryController {

  private final TelemetryUseCase telemetryUseCase;

  public OperatorTelemetryController(TelemetryUseCase telemetryUseCase) {
    this.telemetryUseCase = telemetryUseCase;
  }

  @GetMapping("/latest")
  public List<TelemetryReading> listLatest() {
    return telemetryUseCase.listLatestPerTank();
  }

  @GetMapping("/tanks/{tankId}/history")
  public PagedHistoryView getTankHistory(
      @PathVariable UUID tankId,
      @RequestParam(defaultValue = "24h") String range,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return telemetryUseCase.getTankHistory(tankId, range, page, size);
  }
}
