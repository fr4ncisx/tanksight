package ar.gob.santotome.tanksight.realtime.domain.port;

import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.AlertSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicOverviewView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.ScheduledCutSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.TankSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.ZoneSnapshot;
import java.util.List;
import reactor.core.publisher.Mono;

public final class RealtimePorts {

  private RealtimePorts() {}

  public interface SnapshotStorePort {
    Mono<Void> savePublicOverview(PublicOverviewView overview);

    Mono<PublicOverviewView> getPublicOverview();
  }

  public interface BootstrapClientPort {
    Mono<List<TankSnapshot>> fetchTanks();

    Mono<List<ZoneSnapshot>> fetchZones();

    Mono<List<AlertSnapshot>> fetchActiveAlerts();

    Mono<List<ScheduledCutSnapshot>> fetchActiveCuts();

    Mono<List<TankSnapshot>> fetchLatestTelemetry();
  }
}
