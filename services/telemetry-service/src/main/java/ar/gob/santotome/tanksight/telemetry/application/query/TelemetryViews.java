package ar.gob.santotome.tanksight.telemetry.application.query;

import ar.gob.santotome.tanksight.telemetry.domain.model.AggregatedFlowBucket;
import ar.gob.santotome.tanksight.telemetry.domain.model.TelemetryReading;
import java.util.List;

public final class TelemetryViews {

  private TelemetryViews() {}

  public record IngestResultView(TelemetryReading reading, boolean created) {}

  public record PagedHistoryView(
      List<TelemetryReading> items, int page, int size, long totalElements) {}

  public record PublicFlowMetricsView(
      String range,
      double latestTotalInflowM3h,
      double latestTotalOutflowM3h,
      double latestTotalInflowLs,
      double latestTotalOutflowLs,
      List<AggregatedFlowBucket> buckets) {}
}
