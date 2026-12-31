package ar.gob.santotome.tanksight.telemetry.application.port;

import ar.gob.santotome.tanksight.telemetry.application.command.IngestTelemetryCommand;
import ar.gob.santotome.tanksight.telemetry.application.query.TelemetryViews.IngestResultView;
import ar.gob.santotome.tanksight.telemetry.application.query.TelemetryViews.PagedHistoryView;
import ar.gob.santotome.tanksight.telemetry.application.query.TelemetryViews.PublicFlowMetricsView;
import ar.gob.santotome.tanksight.telemetry.domain.model.TelemetryReading;
import java.util.List;
import java.util.UUID;

public interface TelemetryUseCase {

  IngestResultView ingest(IngestTelemetryCommand command);

  List<TelemetryReading> listLatestPerTank();

  PagedHistoryView getTankHistory(UUID tankId, String range, int page, int size);

  PublicFlowMetricsView getPublicFlowMetrics(String range);
}
