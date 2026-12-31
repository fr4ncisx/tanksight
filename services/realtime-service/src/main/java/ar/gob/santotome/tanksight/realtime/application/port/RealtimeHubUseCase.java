package ar.gob.santotome.tanksight.realtime.application.port;

import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.AlertSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.OperatorDashboardView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicOverviewView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicZoneView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.StreamEnvelope;
import java.util.List;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface RealtimeHubUseCase {

  Mono<Void> bootstrap();

  Mono<PublicOverviewView> getPublicOverview();

  Mono<List<PublicZoneView>> getPublicZones();

  Mono<OperatorDashboardView> getOperatorDashboard();

  Flux<StreamEnvelope> streamPublicEvents();

  Flux<StreamEnvelope> streamOperatorEvents();

  void applyTelemetrySample(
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
      java.time.Instant sampledAt);

  void applyAlertChanged(AlertSnapshot alert);

  void refreshNetworkState();
}
