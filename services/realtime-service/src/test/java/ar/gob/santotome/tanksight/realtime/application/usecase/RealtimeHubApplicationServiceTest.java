package ar.gob.santotome.tanksight.realtime.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.AlertSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.OperatorDashboardView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicOverviewView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.ScheduledCutSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.TankSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.ZoneSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.ServiceCondition;
import ar.gob.santotome.tanksight.realtime.domain.model.ServiceStatus;
import ar.gob.santotome.tanksight.realtime.domain.port.RealtimePorts.BootstrapClientPort;
import ar.gob.santotome.tanksight.realtime.domain.port.RealtimePorts.SnapshotStorePort;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class RealtimeHubApplicationServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-25T15:00:00Z");
  private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

  @Test
  void bootstrapsMergesLatestTelemetryAndStreamsPublicAndOperatorUpdates() {
    BootstrapClientPort bootstrap = mock(BootstrapClientPort.class);
    SnapshotStorePort store = mock(SnapshotStorePort.class);
    UUID tankId = UUID.randomUUID();
    UUID zoneId = UUID.randomUUID();
    UUID alertId = UUID.randomUUID();

    TankSnapshot baseTank =
        new TankSnapshot(
            tankId, "CIST-NORTE", "Cisterna Norte", -31.65, -60.76, 6.0, 1200.0, 100.0, 80.0, 27.8,
            22.2, 4.6, 76.7, 920.0, null, 20.0, "ESTIMATED", NOW);
    TankSnapshot latest =
        new TankSnapshot(
            tankId, "CIST-NORTE", "CIST-NORTE", 0.0, 0.0, 0.0, 1200.0, 50.0, 120.0, 13.9, 33.3,
            3.0, 50.0, 600.0, 514.0, -70.0, "VERIFIED", NOW);
    ZoneSnapshot zone =
        new ZoneSnapshot(zoneId, "ZONE-NORTE", "Zona Norte", tankId, "{}", ServiceStatus.NORMAL, 0, NOW);
    AlertSnapshot openAlert =
        new AlertSnapshot(
            alertId, "TANK", tankId, "CIST-NORTE", zoneId, "ZONE-NORTE", "Zona Norte", "LOW_LEVEL",
            "WARNING", "OPEN", "AT_RISK", 18.0, 20.0, "int", "Baja reserva", NOW, null);
    AlertSnapshot resolvedAlert =
        new AlertSnapshot(
            UUID.randomUUID(), "TANK", tankId, "CIST-NORTE", zoneId, "ZONE-NORTE", "Zona Norte",
            "LOW_LEVEL", "WARNING", "RESOLVED", "NORMAL", 50.0, 20.0, "int", "Normal", NOW, NOW);
    ScheduledCutSnapshot cut =
        new ScheduledCutSnapshot(
            UUID.randomUUID(), zoneId, "ZONE-NORTE", "Zona Norte", NOW.minusSeconds(60),
            NOW.plusSeconds(60), "Válvula", "SCHEDULED");

    when(bootstrap.fetchTanks()).thenReturn(Mono.just(List.of(baseTank)));
    when(bootstrap.fetchZones()).thenReturn(Mono.just(List.of(zone)));
    when(bootstrap.fetchActiveAlerts()).thenReturn(Mono.just(List.of(openAlert, resolvedAlert)));
    when(bootstrap.fetchActiveCuts()).thenReturn(Mono.just(List.of(cut)));
    when(bootstrap.fetchLatestTelemetry()).thenReturn(Mono.just(List.of(latest)));
    when(store.savePublicOverview(any())).thenReturn(Mono.empty());

    RealtimeHubApplicationService hub = new RealtimeHubApplicationService(bootstrap, store, clock);

    StepVerifier.create(hub.getPublicOverview())
        .assertNext(
            overview -> {
              assertThat(overview.totalZones()).isEqualTo(1);
              assertThat(overview.scheduledCutZones()).isEqualTo(1);
              assertThat(overview.overallCondition()).isEqualTo(ServiceCondition.SCHEDULED_CUT);
              assertThat(overview.activeAlertsCount()).isEqualTo(1);
              assertThat(overview.tanks()).hasSize(1);
              assertThat(overview.tanks().get(0).code()).isEqualTo("CIST-NORTE");
              assertThat(overview.zones().get(0).tankId()).isEqualTo(tankId);
            })
        .verifyComplete();

    StepVerifier.create(hub.getPublicZones())
        .assertNext(list -> assertThat(list).hasSize(1))
        .verifyComplete();

    StepVerifier.create(hub.getOperatorDashboard())
        .assertNext(
            (OperatorDashboardView dash) -> {
              assertThat(dash.tanks()).hasSize(1);
              assertThat(dash.tanks().get(0).etaMinutes()).isEqualTo(514.0);
              assertThat(dash.alerts()).hasSize(1);
            })
        .verifyComplete();

    StepVerifier.create(hub.streamOperatorEvents().take(1))
        .then(
            () ->
                hub.applyTelemetrySample(
                    tankId, 40.0, 100.0, 11.1, 27.8, 2.5, 41.7, 500.0, 500.0, -60.0, NOW))
        .assertNext(env -> assertThat(env.eventType()).isEqualTo("telemetry"))
        .verifyComplete();

    StepVerifier.create(hub.streamPublicEvents().take(1))
        .then(() -> hub.applyTelemetrySample(UUID.randomUUID(), 1, 1, 1, 1, 1, 1, 1, null, 0, NOW))
        .assertNext(env -> assertThat(env.eventType()).isEqualTo("public-summary"))
        .verifyComplete();

    AlertSnapshot alertResolved =
        new AlertSnapshot(
            alertId, "TANK", tankId, "CIST-NORTE", zoneId, "ZONE-NORTE", "Zona Norte", "LOW_LEVEL",
            "WARNING", "RESOLVED", "NORMAL", 40.0, 20.0, "int", "Resuelta", NOW, NOW);
    StepVerifier.create(hub.streamPublicEvents().take(3))
        .then(() -> hub.applyAlertChanged(alertResolved))
        .assertNext(env -> assertThat(env.eventType()).isEqualTo("alert"))
        .assertNext(env -> assertThat(env.eventType()).isEqualTo("zone-status"))
        .assertNext(env -> assertThat(env.eventType()).isEqualTo("public-summary"))
        .verifyComplete();

    hub.refreshNetworkState();
    verify(bootstrap, org.mockito.Mockito.times(2)).fetchZones();
  }

  @Test
  void toleratesBootstrapAndSnapshotStoreFailures() {
    BootstrapClientPort bootstrap = mock(BootstrapClientPort.class);
    SnapshotStorePort store = mock(SnapshotStorePort.class);
    when(bootstrap.fetchTanks()).thenReturn(Mono.error(new RuntimeException("down")));
    when(bootstrap.fetchZones()).thenReturn(Mono.error(new RuntimeException("down")));
    when(bootstrap.fetchActiveAlerts()).thenReturn(Mono.error(new RuntimeException("down")));
    when(bootstrap.fetchActiveCuts()).thenReturn(Mono.error(new RuntimeException("down")));
    when(bootstrap.fetchLatestTelemetry()).thenReturn(Mono.error(new RuntimeException("down")));
    when(store.savePublicOverview(any())).thenReturn(Mono.error(new RuntimeException("redis down")));

    RealtimeHubApplicationService hub = new RealtimeHubApplicationService(bootstrap, store, clock);

    StepVerifier.create(hub.bootstrap()).verifyComplete();
    StepVerifier.create(hub.getPublicOverview())
        .assertNext((PublicOverviewView v) -> assertThat(v.totalZones()).isZero())
        .verifyComplete();
  }
}
