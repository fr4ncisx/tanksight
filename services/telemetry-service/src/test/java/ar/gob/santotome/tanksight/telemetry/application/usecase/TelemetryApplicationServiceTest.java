package ar.gob.santotome.tanksight.telemetry.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ar.gob.santotome.tanksight.telemetry.application.command.IngestTelemetryCommand;
import ar.gob.santotome.tanksight.telemetry.domain.exception.TelemetryDomainException;
import ar.gob.santotome.tanksight.telemetry.domain.model.TankGeometryType;
import ar.gob.santotome.tanksight.telemetry.domain.model.TankSpec;
import ar.gob.santotome.tanksight.telemetry.domain.model.TelemetryReading;
import ar.gob.santotome.tanksight.telemetry.domain.port.TankConfigPort;
import ar.gob.santotome.tanksight.telemetry.domain.port.TelemetryOutboxPort;
import ar.gob.santotome.tanksight.telemetry.domain.port.TelemetryRepositoryPort;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TelemetryApplicationServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-25T12:00:00Z");
  private final TelemetryRepositoryPort repo = mock(TelemetryRepositoryPort.class);
  private final TankConfigPort tankConfig = mock(TankConfigPort.class);
  private final TelemetryOutboxPort outbox = mock(TelemetryOutboxPort.class);
  private final TelemetryApplicationService service =
      new TelemetryApplicationService(repo, tankConfig, outbox, Clock.fixed(NOW, ZoneOffset.UTC), 20);

  @Test
  void handlesMissingTankDuplicateIngestAndRangeBucketing() {
    UUID tankId = UUID.randomUUID();
    when(tankConfig.findById(tankId)).thenReturn(Optional.empty());
    assertThatThrownBy(
            () -> service.ingest(new IngestTelemetryCommand(tankId, NOW, 10, 10, 2, "sim", null)))
        .isInstanceOf(TelemetryDomainException.class)
        .extracting("httpStatus")
        .isEqualTo(404);

    TankSpec spec =
        new TankSpec(tankId, "T1", TankGeometryType.PRISMATIC, null, 100.0, 5.0, 500.0, 50, 40, true);
    when(tankConfig.findById(tankId)).thenReturn(Optional.of(spec));
    when(repo.insertIfAbsent(any())).thenReturn(true, false);
    when(repo.findByTankAndTimestamp(tankId, NOW)).thenReturn(Optional.empty());

    assertThat(
            service
                .ingest(new IngestTelemetryCommand(tankId, NOW, 36, 18, 2.5, "sim", "  "))
                .created())
        .isTrue();
    assertThat(
            service
                .ingest(new IngestTelemetryCommand(tankId, NOW, 36, 18, 2.5, "sim", "c1"))
                .created())
        .isFalse();

    when(repo.findAggregatedFlow(any(), any())).thenReturn(List.of());
    when(repo.findLatestPerTank())
        .thenReturn(
            List.of(
                new TelemetryReading(
                    UUID.randomUUID(), tankId, "T1", NOW, 72, 36, 20, 10, 2.5, 50, 250, 500, null, 36, "sim", NOW)));

    assertThat(service.getPublicFlowMetrics(null).range()).isEqualTo("24h");
    assertThat(service.getPublicFlowMetrics("7d").range()).isEqualTo("7d");
    verify(repo).findAggregatedFlow(any(), eq("1 hour"));
    assertThat(service.getPublicFlowMetrics("30d").range()).isEqualTo("30d");
    verify(repo).findAggregatedFlow(any(), eq("6 hours"));
    assertThatThrownBy(() -> service.getPublicFlowMetrics("90d"))
        .isInstanceOf(TelemetryDomainException.class);

    when(repo.findTankHistory(eq(tankId), any(), eq(0), eq(20))).thenReturn(List.of());
    when(repo.countTankHistory(eq(tankId), any())).thenReturn(0L);
    assertThat(service.getTankHistory(tankId, "24h", -1, 100).size()).isEqualTo(20);
  }
}
