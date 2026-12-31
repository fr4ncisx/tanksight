package ar.gob.santotome.tanksight.telemetry.infrastructure.in.rest;

import ar.gob.santotome.tanksight.telemetry.application.command.IngestTelemetryCommand;
import ar.gob.santotome.tanksight.telemetry.application.port.TelemetryUseCase;
import ar.gob.santotome.tanksight.telemetry.application.query.TelemetryViews.IngestResultView;
import ar.gob.santotome.tanksight.telemetry.domain.model.TelemetryReading;
import ar.gob.santotome.tanksight.telemetry.infrastructure.in.rest.TelemetryDtos.IngestTelemetryRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1/telemetry")
public class InternalTelemetryController {

  private final TelemetryUseCase telemetryUseCase;

  public InternalTelemetryController(TelemetryUseCase telemetryUseCase) {
    this.telemetryUseCase = telemetryUseCase;
  }

  @PostMapping
  public ResponseEntity<TelemetryReading> ingest(
      @Valid @RequestBody IngestTelemetryRequest request,
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    IngestResultView result =
        telemetryUseCase.ingest(
            new IngestTelemetryCommand(
                request.tankId(),
                request.sampledAt(),
                request.inflowM3h(),
                request.outflowM3h(),
                request.levelMeters(),
                request.source(),
                correlationId));
    return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
        .body(result.reading());
  }

  @GetMapping("/latest")
  public List<TelemetryReading> listLatest() {
    return telemetryUseCase.listLatestPerTank();
  }
}
