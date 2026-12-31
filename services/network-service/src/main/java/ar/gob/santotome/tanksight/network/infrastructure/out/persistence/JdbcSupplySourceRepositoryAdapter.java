package ar.gob.santotome.tanksight.network.infrastructure.out.persistence;

import ar.gob.santotome.tanksight.network.domain.model.DataConfidence;
import ar.gob.santotome.tanksight.network.domain.model.SupplySource;
import ar.gob.santotome.tanksight.network.domain.model.SupplySourceType;
import ar.gob.santotome.tanksight.network.domain.port.SupplySourceRepositoryPort;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcSupplySourceRepositoryAdapter implements SupplySourceRepositoryPort {

  private final JdbcClient jdbcClient;

  public JdbcSupplySourceRepositoryAdapter(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public SupplySource save(SupplySource source) {
    jdbcClient
        .sql(
            """
            INSERT INTO supply_sources
              (id, code, name, source_type, nominal_inflow_m3h, data_confidence, active, created_at, updated_at)
            VALUES
              (:id, :code, :name, :sourceType, :nominalInflowM3h, :dataConfidence, :active, :createdAt, :updatedAt)
            """)
        .param("id", source.id())
        .param("code", source.code())
        .param("name", source.name())
        .param("sourceType", source.sourceType().name())
        .param("nominalInflowM3h", source.nominalInflowM3h())
        .param("dataConfidence", source.dataConfidence().name())
        .param("active", source.active())
        .param("createdAt", OffsetDateTime.ofInstant(source.createdAt(), ZoneOffset.UTC))
        .param("updatedAt", OffsetDateTime.ofInstant(source.updatedAt(), ZoneOffset.UTC))
        .update();
    return source;
  }

  @Override
  public SupplySource update(SupplySource source) {
    jdbcClient
        .sql(
            """
            UPDATE supply_sources
            SET name = :name,
                source_type = :sourceType,
                nominal_inflow_m3h = :nominalInflowM3h,
                data_confidence = :dataConfidence,
                active = :active,
                updated_at = :updatedAt
            WHERE id = :id
            """)
        .param("id", source.id())
        .param("name", source.name())
        .param("sourceType", source.sourceType().name())
        .param("nominalInflowM3h", source.nominalInflowM3h())
        .param("dataConfidence", source.dataConfidence().name())
        .param("active", source.active())
        .param("updatedAt", OffsetDateTime.ofInstant(source.updatedAt(), ZoneOffset.UTC))
        .update();
    return source;
  }

  @Override
  public Optional<SupplySource> findById(UUID id) {
    return jdbcClient
        .sql("SELECT * FROM supply_sources WHERE id = :id")
        .param("id", id)
        .query(this::mapRow)
        .optional();
  }

  @Override
  public Optional<SupplySource> findByCode(String code) {
    return jdbcClient
        .sql("SELECT * FROM supply_sources WHERE code = :code")
        .param("code", code)
        .query(this::mapRow)
        .optional();
  }

  @Override
  public List<SupplySource> findPage(int offset, int limit) {
    return jdbcClient
        .sql("SELECT * FROM supply_sources ORDER BY code ASC LIMIT :limit OFFSET :offset")
        .param("limit", limit)
        .param("offset", offset)
        .query(this::mapRow)
        .list();
  }

  @Override
  public long count() {
    return jdbcClient.sql("SELECT COUNT(*) FROM supply_sources").query(Long.class).single();
  }

  private SupplySource mapRow(ResultSet rs, int rowNum) throws SQLException {
    return new SupplySource(
        rs.getObject("id", UUID.class),
        rs.getString("code"),
        rs.getString("name"),
        SupplySourceType.valueOf(rs.getString("source_type")),
        rs.getDouble("nominal_inflow_m3h"),
        DataConfidence.valueOf(rs.getString("data_confidence")),
        rs.getBoolean("active"),
        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
        rs.getObject("updated_at", OffsetDateTime.class).toInstant());
  }
}
