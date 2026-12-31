package ar.gob.santotome.tanksight.alerting.application.query;

import ar.gob.santotome.tanksight.alerting.domain.model.AlertSeverity;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertStatus;
import ar.gob.santotome.tanksight.alerting.domain.model.DerivedZoneStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AlertViews {

  private AlertViews() {}

  public record PublicAlertView(
      UUID id,
      UUID zoneId,
      String zoneCode,
      String zoneName,
      AlertSeverity severity,
      AlertStatus status,
      DerivedZoneStatus derivedZoneStatus,
      String publicMessage,
      Instant openedAt,
      Instant resolvedAt) {}

  public record PagedView<T>(List<T> items, int page, int size, long totalElements) {}
}
