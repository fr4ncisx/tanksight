package ar.gob.santotome.tanksight.alerting.application.port;

import ar.gob.santotome.tanksight.alerting.application.query.AlertViews.PagedView;
import ar.gob.santotome.tanksight.alerting.application.query.AlertViews.PublicAlertView;
import ar.gob.santotome.tanksight.alerting.domain.model.Alert;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertStatus;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.ComplaintEvent;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.TelemetrySampleEvent;
import java.util.List;
import java.util.UUID;

public interface AlertingUseCase {

  void evaluateTelemetry(TelemetrySampleEvent event);

  void evaluateComplaint(ComplaintEvent event);

  PagedView<PublicAlertView> listPublicAlerts(int page, int size, boolean activeOnly);

  PagedView<Alert> listOperatorAlerts(int page, int size, AlertStatus status);

  List<Alert> listAllActiveAlerts();

  Alert acknowledge(UUID alertId, String actorId, String correlationId);

  Alert resolve(UUID alertId, String actorId, String correlationId);
}
