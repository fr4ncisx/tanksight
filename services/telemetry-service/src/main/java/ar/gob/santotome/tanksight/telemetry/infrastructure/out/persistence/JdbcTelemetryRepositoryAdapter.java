package ar.gob.santotome.tanksight.telemetry.infrastructure.out.persistence;

import ar.gob.santotome.tanksight.telemetry.domain.model.AggregatedFlowBucket;
import ar.gob.santotome.tanksight.telemetry.domain.model.TelemetryReading;
import ar.gob.santotome.tanksight.telemetry.domain.port.TelemetryRepositoryPort;
import ar.gob.santotome.tanksight.telemetry.domain.service.HydraulicEngine;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcTelemetryRepositoryAdapter implements TelemetryRepositoryPort {

  private final JdbcClient jdbcClient;

  public JdbcTelemetryRepositoryAdapter(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public boolean insertIfAbsent(TelemetryReading r) {
    int rows =
        jdbcClient
            .sql(
                """
                INSERT INTO telemetry_readings
                  (tank_id, sampled_at, reading_id, tank_code, inflow_m3h, outflow_m3h, inflow_ls, outflow_ls,
                   level_meters, level_pct, volume_m3, max_capacity_m3, eta_minutes, net_flow_m3h, source, created_at)
                VALUES
                  (:tankId, :sampledAt, :readingId, :tankCode, :inflowM3h, :outflowM3h, :inflowLs, :outflowLs,
                   :levelMeters, :levelPct, :volumeM3, :maxCapacityM3, :etaMinutes, :netFlowM3h, :source, :createdAt)
                ON CONFLICT (tank_id, sampled_at) DO NOTHING
                """)
            .param("tankId", r.tankId())
            .param("sampledAt", OffsetDateTime.ofInstant(r.sampledAt(), ZoneOffset.UTC))
            .param("readingId", r.readingId())
            .param("tankCode", r.tankCode())
            .param("inflowM3h", r.inflowM3h())
            .param("outflowM3h", r.outflowM3h())
            .param("inflowLs", r.inflowLs())
            .param("outflowLs", r.outflowLs())
            .param("levelMeters", r.levelMeters())
            .param("levelPct", r.levelPct())
            .param("volumeM3", r.volumeM3())
            .param("maxCapacityM3", r.maxCapacityM3())
            .param("etaMinutes", r.etaMinutes(), Types.DOUBLE)
            .param("netFlowM3h", r.netFlowM3h())
            .param("source", r.source())
            .param("createdAt", OffsetDateTime.ofInstant(r.createdAt(), ZoneOffset.UTC))
            .update();
    return rows > 0;
  }

  @Override
  public Optional<TelemetryReading> findByTankAndTimestamp(UUID tankId, Instant sampledAt) {
    return jdbcClient
        .sql(
            """
            SELECT * FROM telemetry_readings
            WHERE tank_id = :tankId AND sampled_at = :sampledAt
            """)
        .param("tankId", tankId)
        .param("sampledAt", OffsetDateTime.ofInstant(sampledAt, ZoneOffset.UTC))
        .query(this::mapReading)
        .optional();
  }

  @Override
  public List<TelemetryReading> findLatestPerTank() {
    return jdbcClient
        .sql(
            """
            SELECT DISTINCT ON (tank_id) *
            FROM telemetry_readings
            ORDER BY tank_id, sampled_at DESC
            """)
        .query(this::mapReading)
        .list();
  }

  @Override
  public List<TelemetryReading> findTankHistory(
      UUID tankId, Instant since, int offset, int limit) {
    return jdbcClient
        .sql(
            """
            SELECT * FROM telemetry_readings
            WHERE tank_id = :tankId AND sampled_at >= :since
            ORDER BY sampled_at DESC
            LIMIT :limit OFFSET :offset
            """)
        .param("tankId", tankId)
        .param("since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC))
        .param("limit", limit)
        .param("offset", offset)
        .query(this::mapReading)
        .list();
  }

  @Override
  public long countTankHistory(UUID tankId, Instant since) {
    return jdbcClient
        .sql(
            """
            SELECT COUNT(*) FROM telemetry_readings
            WHERE tank_id = :tankId AND sampled_at >= :since
            """)
        .param("tankId", tankId)
        .param("since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC))
        .query(Long.class)
        .single();
  }

  @Override
  public List<AggregatedFlowBucket> findAggregatedFlow(Instant since, String bucketInterval) {
    return jdbcClient
        .sql(
            """
            SELECT bucket,
                   SUM(avg_inflow_m3h) AS total_inflow_m3h,
                   SUM(avg_outflow_m3h) AS total_outflow_m3h,
                   SUM(sample_count) AS total_samples
            FROM (
                SELECT time_bucket(CAST(:bucketInterval AS INTERVAL), sampled_at) AS bucket,
                       tank_id,
                       AVG(inflow_m3h) AS avg_inflow_m3h,
                       AVG(outflow_m3h) AS avg_outflow_m3h,
                       COUNT(*) AS sample_count
                FROM telemetry_readings
                WHERE sampled_at >= :since
                GROUP BY bucket, tank_id
            ) per_tank
            GROUP BY bucket
            ORDER BY bucket ASC
            """)
        .param("bucketInterval", bucketInterval)
        .param("since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC))
        .query(this::mapBucket)
        .list();
  }

  private TelemetryReading mapReading(ResultSet rs, int rowNum) throws SQLException {
    Object etaObj = rs.getObject("eta_minutes");
    return new TelemetryReading(
        rs.getObject("reading_id", UUID.class),
        rs.getObject("tank_id", UUID.class),
        rs.getString("tank_code"),
        rs.getObject("sampled_at", OffsetDateTime.class).toInstant(),
        rs.getDouble("inflow_m3h"),
        rs.getDouble("outflow_m3h"),
        rs.getDouble("inflow_ls"),
        rs.getDouble("outflow_ls"),
        rs.getDouble("level_meters"),
        rs.getDouble("level_pct"),
        rs.getDouble("volume_m3"),
        rs.getDouble("max_capacity_m3"),
        etaObj != null ? ((Number) etaObj).doubleValue() : null,
        rs.getDouble("net_flow_m3h"),
        rs.getString("source"),
        rs.getObject("created_at", OffsetDateTime.class).toInstant());
  }

  private AggregatedFlowBucket mapBucket(ResultSet rs, int rowNum) throws SQLException {
    double inM3h = HydraulicEngine.round2(rs.getDouble("total_inflow_m3h"));
    double outM3h = HydraulicEngine.round2(rs.getDouble("total_outflow_m3h"));
    return new AggregatedFlowBucket(
        rs.getObject("bucket", OffsetDateTime.class).toInstant(),
        inM3h,
        outM3h,
        HydraulicEngine.round2(inM3h / 3.6),
        HydraulicEngine.round2(outM3h / 3.6),
        rs.getLong("total_samples"));
  }
}
