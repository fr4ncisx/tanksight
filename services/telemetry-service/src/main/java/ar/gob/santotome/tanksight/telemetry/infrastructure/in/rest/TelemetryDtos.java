package ar.gob.santotome.tanksight.telemetry.infrastructure.in.rest;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class TelemetryDtos {

  private TelemetryDtos() {}

  public record IngestTelemetryRequest(
      @NotNull UUID tankId,
      @NotNull Instant sampledAt,
      @NotNull @DecimalMin("0.0") Double inflowM3h,
      @NotNull @DecimalMin("0.0") Double outflowM3h,
      @NotNull @DecimalMin("0.0") Double levelMeters,
      @Size(max = 64) String source) {}
}
