package ar.gob.santotome.tanksight.telemetry.application.usecase;

import ar.gob.santotome.tanksight.telemetry.application.command.IngestTelemetryCommand;
import ar.gob.santotome.tanksight.telemetry.application.port.TelemetryUseCase;
import ar.gob.santotome.tanksight.telemetry.application.query.TelemetryViews.IngestResultView;
import ar.gob.santotome.tanksight.telemetry.application.query.TelemetryViews.PagedHistoryView;
import ar.gob.santotome.tanksight.telemetry.application.query.TelemetryViews.PublicFlowMetricsView;
import ar.gob.santotome.tanksight.telemetry.domain.exception.TelemetryDomainException;
import ar.gob.santotome.tanksight.telemetry.domain.model.AggregatedFlowBucket;
import ar.gob.santotome.tanksight.telemetry.domain.model.TankSpec;
import ar.gob.santotome.tanksight.telemetry.domain.model.TelemetryReading;
import ar.gob.santotome.tanksight.telemetry.domain.port.TankConfigPort;
import ar.gob.santotome.tanksight.telemetry.domain.port.TelemetryOutboxPort;
import ar.gob.santotome.tanksight.telemetry.domain.port.TelemetryRepositoryPort;
import ar.gob.santotome.tanksight.telemetry.domain.service.HydraulicEngine;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

public class TelemetryApplicationService implements TelemetryUseCase {

  private final TelemetryRepositoryPort telemetryRepository;
  private final TankConfigPort tankConfigPort;
  private final TelemetryOutboxPort outboxPort;
  private final Clock clock;
  private final int maxPageSize;

  public TelemetryApplicationService(
      TelemetryRepositoryPort telemetryRepository,
      TankConfigPort tankConfigPort,
      TelemetryOutboxPort outboxPort,
      Clock clock,
      int maxPageSize) {
    this.telemetryRepository = telemetryRepository;
    this.tankConfigPort = tankConfigPort;
    this.outboxPort = outboxPort;
    this.clock = clock;
    this.maxPageSize = maxPageSize;
  }

  @Override
  @Transactional
  public IngestResultView ingest(IngestTelemetryCommand command) {
    TankSpec tank =
        tankConfigPort
            .findById(command.tankId())
            .orElseThrow(
                () -> new TelemetryDomainException("TANK_NOT_FOUND", "Tank not found", 404));
    Instant now = Instant.now(clock);
    TelemetryReading reading =
        HydraulicEngine.compute(
            tank,
            command.sampledAt(),
            command.inflowM3h(),
            command.outflowM3h(),
            command.levelMeters(),
            command.source(),
            now);

    boolean inserted = telemetryRepository.insertIfAbsent(reading);
    if (!inserted) {
      Optional<TelemetryReading> existing =
          telemetryRepository.findByTankAndTimestamp(command.tankId(), command.sampledAt());
      return new IngestResultView(existing.orElse(reading), false);
    }

    String corr =
        (command.correlationId() == null || command.correlationId().isBlank())
            ? UUID.randomUUID().toString()
            : command.correlationId().trim();
    outboxPort.appendSampled(reading, corr, now);
    return new IngestResultView(reading, true);
  }

  @Override
  public List<TelemetryReading> listLatestPerTank() {
    return telemetryRepository.findLatestPerTank();
  }

  @Override
  public PagedHistoryView getTankHistory(UUID tankId, String range, int page, int size) {
    Duration window = parseRangeDuration(range);
    int safePage = Math.max(0, page);
    int safeSize = Math.min(Math.max(1, size), maxPageSize);
    Instant since = Instant.now(clock).minus(window);
    List<TelemetryReading> items =
        telemetryRepository.findTankHistory(tankId, since, safePage * safeSize, safeSize);
    long total = telemetryRepository.countTankHistory(tankId, since);
    return new PagedHistoryView(items, safePage, safeSize, total);
  }

  @Override
  public PublicFlowMetricsView getPublicFlowMetrics(String range) {
    String normalized = normalizeRange(range);
    Duration window = parseRangeDuration(normalized);
    String bucketInterval =
        switch (normalized) {
          case "7d" -> "1 hour";
          case "30d" -> "6 hours";
          default -> "5 minutes";
        };
    Instant since = Instant.now(clock).minus(window);
    List<AggregatedFlowBucket> buckets =
        telemetryRepository.findAggregatedFlow(since, bucketInterval);
    List<TelemetryReading> latest = telemetryRepository.findLatestPerTank();
    double totalInM3h =
        HydraulicEngine.round2(
            latest.stream().mapToDouble(TelemetryReading::inflowM3h).sum());
    double totalOutM3h =
        HydraulicEngine.round2(
            latest.stream().mapToDouble(TelemetryReading::outflowM3h).sum());
    double totalInLs = HydraulicEngine.round2(totalInM3h / 3.6);
    double totalOutLs = HydraulicEngine.round2(totalOutM3h / 3.6);
    return new PublicFlowMetricsView(
        normalized, totalInM3h, totalOutM3h, totalInLs, totalOutLs, buckets);
  }

  private static String normalizeRange(String range) {
    if (range == null || range.isBlank()) {
      return "24h";
    }
    return switch (range.trim().toLowerCase()) {
      case "24h", "7d", "30d" -> range.trim().toLowerCase();
      default ->
          throw new TelemetryDomainException(
              "INVALID_RANGE", "Supported ranges are 24h, 7d, 30d", 400);
    };
  }

  private static Duration parseRangeDuration(String range) {
    return switch (normalizeRange(range)) {
      case "7d" -> Duration.ofDays(7);
      case "30d" -> Duration.ofDays(30);
      default -> Duration.ofHours(24);
    };
  }
}
