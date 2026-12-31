package ar.gob.santotome.tanksight.network.infrastructure.out.persistence;

import ar.gob.santotome.tanksight.network.domain.model.ScheduledCut;
import ar.gob.santotome.tanksight.network.domain.model.ScheduledCutStatus;
import ar.gob.santotome.tanksight.network.domain.port.ScheduledCutRepositoryPort;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcScheduledCutRepositoryAdapter implements ScheduledCutRepositoryPort {

  private static final String BASE_SELECT =
      """
      SELECT sc.id, sc.zone_id, z.code AS zone_code, z.name AS zone_name,
             sc.starts_at, sc.ends_at, sc.reason, sc.status, sc.created_at, sc.updated_at
      FROM scheduled_cuts sc
      JOIN zones z ON z.id = sc.zone_id
      """;

  private final JdbcClient jdbcClient;

  public JdbcScheduledCutRepositoryAdapter(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public ScheduledCut save(ScheduledCut cut) {
    jdbcClient
        .sql(
            """
            INSERT INTO scheduled_cuts
              (id, zone_id, starts_at, ends_at, reason, status, created_at, updated_at)
            VALUES
              (:id, :zoneId, :startsAt, :endsAt, :reason, :status, :createdAt, :updatedAt)
            """)
        .param("id", cut.id())
        .param("zoneId", cut.zoneId())
        .param("startsAt", OffsetDateTime.ofInstant(cut.startsAt(), ZoneOffset.UTC))
        .param("endsAt", OffsetDateTime.ofInstant(cut.endsAt(), ZoneOffset.UTC))
        .param("reason", cut.reason())
        .param("status", cut.status().name())
        .param("createdAt", OffsetDateTime.ofInstant(cut.createdAt(), ZoneOffset.UTC))
        .param("updatedAt", OffsetDateTime.ofInstant(cut.updatedAt(), ZoneOffset.UTC))
        .update();
    return cut;
  }

  @Override
  public ScheduledCut update(ScheduledCut cut) {
    jdbcClient
        .sql(
            """
            UPDATE scheduled_cuts
            SET starts_at = :startsAt,
                ends_at = :endsAt,
                reason = :reason,
                status = :status,
                updated_at = :updatedAt
            WHERE id = :id
            """)
        .param("id", cut.id())
        .param("startsAt", OffsetDateTime.ofInstant(cut.startsAt(), ZoneOffset.UTC))
        .param("endsAt", OffsetDateTime.ofInstant(cut.endsAt(), ZoneOffset.UTC))
        .param("reason", cut.reason())
        .param("status", cut.status().name())
        .param("updatedAt", OffsetDateTime.ofInstant(cut.updatedAt(), ZoneOffset.UTC))
        .update();
    return cut;
  }

  @Override
  public Optional<ScheduledCut> findById(UUID id) {
    return jdbcClient
        .sql(BASE_SELECT + " WHERE sc.id = :id")
        .param("id", id)
        .query(this::mapRow)
        .optional();
  }

  @Override
  public List<ScheduledCut> findPage(int offset, int limit, boolean activeOnly, Instant now) {
    if (activeOnly) {
      OffsetDateTime nowTs = OffsetDateTime.ofInstant(now, ZoneOffset.UTC);
      return jdbcClient
          .sql(
              BASE_SELECT
                  + """
                  WHERE sc.status <> 'CANCELLED'
                    AND sc.starts_at <= :now
                    AND sc.ends_at >= :now
                  ORDER BY sc.starts_at ASC
                  LIMIT :limit OFFSET :offset
                  """)
          .param("now", nowTs)
          .param("limit", limit)
          .param("offset", offset)
          .query(this::mapRow)
          .list();
    }
    return jdbcClient
        .sql(BASE_SELECT + " ORDER BY sc.starts_at DESC LIMIT :limit OFFSET :offset")
        .param("limit", limit)
        .param("offset", offset)
        .query(this::mapRow)
        .list();
  }

  @Override
  public List<ScheduledCut> findAllActive(Instant now) {
    OffsetDateTime nowTs = OffsetDateTime.ofInstant(now, ZoneOffset.UTC);
    return jdbcClient
        .sql(
            BASE_SELECT
                + """
                WHERE sc.status <> 'CANCELLED'
                  AND sc.starts_at <= :now
                  AND sc.ends_at >= :now
                ORDER BY sc.starts_at ASC
                """)
        .param("now", nowTs)
        .query(this::mapRow)
        .list();
  }

  @Override
  public long count(boolean activeOnly, Instant now) {
    if (activeOnly) {
      OffsetDateTime nowTs = OffsetDateTime.ofInstant(now, ZoneOffset.UTC);
      return jdbcClient
          .sql(
              """
              SELECT COUNT(*)
              FROM scheduled_cuts
              WHERE status <> 'CANCELLED'
                AND starts_at <= :now
                AND ends_at >= :now
              """)
          .param("now", nowTs)
          .query(Long.class)
          .single();
    }
    return jdbcClient.sql("SELECT COUNT(*) FROM scheduled_cuts").query(Long.class).single();
  }

  private ScheduledCut mapRow(ResultSet rs, int rowNum) throws SQLException {
    return new ScheduledCut(
        rs.getObject("id", UUID.class),
        rs.getObject("zone_id", UUID.class),
        rs.getString("zone_code"),
        rs.getString("zone_name"),
        rs.getObject("starts_at", OffsetDateTime.class).toInstant(),
        rs.getObject("ends_at", OffsetDateTime.class).toInstant(),
        rs.getString("reason"),
        ScheduledCutStatus.valueOf(rs.getString("status")),
        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
        rs.getObject("updated_at", OffsetDateTime.class).toInstant());
  }
}
