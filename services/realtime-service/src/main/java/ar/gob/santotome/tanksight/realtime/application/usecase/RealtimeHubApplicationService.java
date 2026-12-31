package ar.gob.santotome.tanksight.realtime.application.usecase;

import ar.gob.santotome.tanksight.realtime.application.port.RealtimeHubUseCase;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.AlertSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.OperatorDashboardView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicAlertSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicOverviewView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicZoneView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.ScheduledCutSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.StreamEnvelope;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.TankSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.ZoneSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.port.RealtimePorts.BootstrapClientPort;
import ar.gob.santotome.tanksight.realtime.domain.port.RealtimePorts.SnapshotStorePort;
import ar.gob.santotome.tanksight.realtime.domain.service.ZoneStatusProjector;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

public class RealtimeHubApplicationService implements RealtimeHubUseCase {

  private final BootstrapClientPort bootstrapClient;
  private final SnapshotStorePort snapshotStore;
  private final Clock clock;

  private final Map<UUID, TankSnapshot> tanks = new ConcurrentHashMap<>();
  private final Map<UUID, ZoneSnapshot> zones = new ConcurrentHashMap<>();
  private final Map<UUID, AlertSnapshot> alerts = new ConcurrentHashMap<>();
  private final Map<UUID, ScheduledCutSnapshot> cuts = new ConcurrentHashMap<>();

  private final Sinks.Many<StreamEnvelope> publicSink =
      Sinks.many().multicast().directBestEffort();
  private final Sinks.Many<StreamEnvelope> operatorSink =
      Sinks.many().multicast().directBestEffort();

  public RealtimeHubApplicationService(
      BootstrapClientPort bootstrapClient, SnapshotStorePort snapshotStore, Clock clock) {
    this.bootstrapClient = bootstrapClient;
    this.snapshotStore = snapshotStore;
    this.clock = clock;
  }

  @Override
  public Mono<Void> bootstrap() {
    return Mono.zip(
            bootstrapClient.fetchTanks().onErrorReturn(List.of()),
            bootstrapClient.fetchZones().onErrorReturn(List.of()),
            bootstrapClient.fetchActiveAlerts().onErrorReturn(List.of()),
            bootstrapClient.fetchActiveCuts().onErrorReturn(List.of()),
            bootstrapClient.fetchLatestTelemetry().onErrorReturn(List.of()))
        .flatMap(
            tuple -> {
              if (!tuple.getT1().isEmpty()) {
                tanks.clear();
                for (TankSnapshot t : tuple.getT1()) {
                  tanks.put(t.id(), t);
                }
              }
              for (TankSnapshot latest : tuple.getT5()) {
                mergeTelemetry(
                    latest.id(),
                    latest.inflowM3h(),
                    latest.outflowM3h(),
                    latest.inflowLs(),
                    latest.outflowLs(),
                    latest.levelMeters(),
                    latest.levelPct(),
                    latest.volumeM3(),
                    latest.etaMinutes(),
                    latest.netFlowM3h(),
                    latest.sampledAt());
              }
              if (!tuple.getT2().isEmpty()) {
                zones.clear();
                for (ZoneSnapshot z : tuple.getT2()) {
                  zones.put(z.id(), z);
                }
              }
              alerts.clear();
              for (AlertSnapshot a : tuple.getT3()) {
                if ("OPEN".equalsIgnoreCase(a.status())
                    || "ACKNOWLEDGED".equalsIgnoreCase(a.status())) {
                  alerts.put(a.id(), a);
                }
              }
              cuts.clear();
              for (ScheduledCutSnapshot c : tuple.getT4()) {
                cuts.put(c.id(), c);
              }
              return persistAndEmitSummary();
            });
  }

  @Override
  public Mono<PublicOverviewView> getPublicOverview() {
    if (zones.isEmpty()) {
      return bootstrap().then(Mono.fromSupplier(this::buildPublicOverview));
    }
    return Mono.fromSupplier(this::buildPublicOverview);
  }

  @Override
  public Mono<List<PublicZoneView>> getPublicZones() {
    return getPublicOverview().map(PublicOverviewView::zones);
  }

  @Override
  public Mono<OperatorDashboardView> getOperatorDashboard() {
    return getPublicOverview()
        .map(
            summary ->
                new OperatorDashboardView(
                    Instant.now(clock),
                    summary,
                    List.copyOf(tanks.values()),
                    List.copyOf(alerts.values()),
                    List.copyOf(zones.values()),
                    List.copyOf(cuts.values())));
  }

  @Override
  public Flux<StreamEnvelope> streamPublicEvents() {
    return publicSink.asFlux();
  }

  @Override
  public Flux<StreamEnvelope> streamOperatorEvents() {
    return operatorSink.asFlux();
  }

  @Override
  public void applyTelemetrySample(
      UUID tankId,
      double inflowM3h,
      double outflowM3h,
      double inflowLs,
      double outflowLs,
      double levelMeters,
      double levelPct,
      double volumeM3,
      Double etaMinutes,
      double netFlowM3h,
      Instant sampledAt) {
    TankSnapshot updated =
        mergeTelemetry(
            tankId,
            inflowM3h,
            outflowM3h,
            inflowLs,
            outflowLs,
            levelMeters,
            levelPct,
            volumeM3,
            etaMinutes,
            netFlowM3h,
            sampledAt);
    if (updated != null) {
      operatorSink.tryEmitNext(
          new StreamEnvelope("telemetry", UUID.randomUUID().toString(), Instant.now(clock), updated));
    }
    PublicOverviewView summary = buildPublicOverview();
    snapshotStore.savePublicOverview(summary).subscribe();
    publicSink.tryEmitNext(
        new StreamEnvelope(
            "public-summary", UUID.randomUUID().toString(), summary.updatedAt(), summary));
  }

  @Override
  public void applyAlertChanged(AlertSnapshot alert) {
    Instant now = Instant.now(clock);
    if ("RESOLVED".equalsIgnoreCase(alert.status())) {
      alerts.remove(alert.id());
    } else {
      alerts.put(alert.id(), alert);
    }
    operatorSink.tryEmitNext(
        new StreamEnvelope("alert", UUID.randomUUID().toString(), now, alert));

    PublicAlertSnapshot publicAlert =
        new PublicAlertSnapshot(
            alert.id(),
            alert.zoneId(),
            alert.zoneCode(),
            alert.zoneName(),
            alert.severity(),
            alert.status(),
            alert.derivedZoneStatus(),
            ZoneStatusProjector.deriveAlertCondition(alert),
            alert.publicMessage(),
            alert.openedAt(),
            alert.resolvedAt());
    publicSink.tryEmitNext(
        new StreamEnvelope("alert", UUID.randomUUID().toString(), now, publicAlert));

    PublicOverviewView summary = buildPublicOverview();
    snapshotStore.savePublicOverview(summary).subscribe();
    publicSink.tryEmitNext(
        new StreamEnvelope("zone-status", UUID.randomUUID().toString(), now, summary.zones()));
    publicSink.tryEmitNext(
        new StreamEnvelope("public-summary", UUID.randomUUID().toString(), now, summary));
  }

  @Override
  public void refreshNetworkState() {
    bootstrap().subscribe();
  }

  private TankSnapshot mergeTelemetry(
      UUID tankId,
      double inflowM3h,
      double outflowM3h,
      double inflowLs,
      double outflowLs,
      double levelMeters,
      double levelPct,
      double volumeM3,
      Double etaMinutes,
      double netFlowM3h,
      Instant sampledAt) {
    TankSnapshot existing = tanks.get(tankId);
    if (existing == null) {
      return null;
    }
    TankSnapshot updated =
        new TankSnapshot(
            existing.id(),
            existing.code(),
            existing.name(),
            existing.latitude(),
            existing.longitude(),
            existing.maxHeightMeters(),
            existing.maxCapacityM3(),
            inflowM3h,
            outflowM3h,
            inflowLs,
            outflowLs,
            levelMeters,
            levelPct,
            volumeM3,
            etaMinutes,
            netFlowM3h,
            existing.dataConfidence(),
            sampledAt);
    tanks.put(tankId, updated);
    return updated;
  }

  private PublicOverviewView buildPublicOverview() {
    return ZoneStatusProjector.buildPublicOverview(
        List.copyOf(zones.values()),
        List.copyOf(tanks.values()),
        List.copyOf(alerts.values()),
        List.copyOf(cuts.values()),
        Instant.now(clock));
  }

  private Mono<Void> persistAndEmitSummary() {
    PublicOverviewView summary = buildPublicOverview();
    publicSink.tryEmitNext(
        new StreamEnvelope(
            "public-summary", UUID.randomUUID().toString(), summary.updatedAt(), summary));
    publicSink.tryEmitNext(
        new StreamEnvelope(
            "zone-status", UUID.randomUUID().toString(), summary.updatedAt(), summary.zones()));
    return snapshotStore.savePublicOverview(summary).onErrorResume(ex -> Mono.empty());
  }
}
