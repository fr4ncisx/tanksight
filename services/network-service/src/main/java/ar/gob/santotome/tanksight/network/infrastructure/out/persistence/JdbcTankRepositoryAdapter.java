package ar.gob.santotome.tanksight.network.infrastructure.out.persistence;

import ar.gob.santotome.tanksight.network.domain.model.DataConfidence;
import ar.gob.santotome.tanksight.network.domain.model.Tank;
import ar.gob.santotome.tanksight.network.domain.model.TankGeometryType;
import ar.gob.santotome.tanksight.network.domain.port.TankRepositoryPort;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcTankRepositoryAdapter implements TankRepositoryPort {

  private final JdbcClient jdbcClient;

  public JdbcTankRepositoryAdapter(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public Tank save(Tank tank) {
    jdbcClient
        .sql(
            """
            INSERT INTO tanks
              (id, code, name, geometry_type, radius_meters, base_area_m2, max_height_meters, max_capacity_m3,
               latitude, longitude, baseline_inflow_m3h, baseline_outflow_m3h, supply_source_id, upstream_tank_id,
               data_confidence, active, created_at, updated_at)
            VALUES
              (:id, :code, :name, :geometryType, :radiusMeters, :baseAreaM2, :maxHeightMeters, :maxCapacityM3,
               :latitude, :longitude, :baselineInflowM3h, :baselineOutflowM3h, :supplySourceId, :upstreamTankId,
               :dataConfidence, :active, :createdAt, :updatedAt)
            """)
        .param("id", tank.id())
        .param("code", tank.code())
        .param("name", tank.name())
        .param("geometryType", tank.geometryType().name())
        .param("radiusMeters", tank.radiusMeters(), Types.DOUBLE)
        .param("baseAreaM2", tank.baseAreaM2(), Types.DOUBLE)
        .param("maxHeightMeters", tank.maxHeightMeters())
        .param("maxCapacityM3", tank.maxCapacityM3())
        .param("latitude", tank.latitude())
        .param("longitude", tank.longitude())
        .param("baselineInflowM3h", tank.baselineInflowM3h())
        .param("baselineOutflowM3h", tank.baselineOutflowM3h())
        .param("supplySourceId", tank.supplySourceId())
        .param("upstreamTankId", tank.upstreamTankId(), Types.OTHER)
        .param("dataConfidence", tank.dataConfidence().name())
        .param("active", tank.active())
        .param("createdAt", OffsetDateTime.ofInstant(tank.createdAt(), ZoneOffset.UTC))
        .param("updatedAt", OffsetDateTime.ofInstant(tank.updatedAt(), ZoneOffset.UTC))
        .update();
    return tank;
  }

  @Override
  public Tank update(Tank tank) {
    jdbcClient
        .sql(
            """
            UPDATE tanks
            SET name = :name,
                geometry_type = :geometryType,
                radius_meters = :radiusMeters,
                base_area_m2 = :baseAreaM2,
                max_height_meters = :maxHeightMeters,
                max_capacity_m3 = :maxCapacityM3,
                latitude = :latitude,
                longitude = :longitude,
                baseline_inflow_m3h = :baselineInflowM3h,
                baseline_outflow_m3h = :baselineOutflowM3h,
                supply_source_id = :supplySourceId,
                upstream_tank_id = :upstreamTankId,
                data_confidence = :dataConfidence,
                active = :active,
                updated_at = :updatedAt
            WHERE id = :id
            """)
        .param("id", tank.id())
        .param("name", tank.name())
        .param("geometryType", tank.geometryType().name())
        .param("radiusMeters", tank.radiusMeters(), Types.DOUBLE)
        .param("baseAreaM2", tank.baseAreaM2(), Types.DOUBLE)
        .param("maxHeightMeters", tank.maxHeightMeters())
        .param("maxCapacityM3", tank.maxCapacityM3())
        .param("latitude", tank.latitude())
        .param("longitude", tank.longitude())
        .param("baselineInflowM3h", tank.baselineInflowM3h())
        .param("baselineOutflowM3h", tank.baselineOutflowM3h())
        .param("supplySourceId", tank.supplySourceId())
        .param("upstreamTankId", tank.upstreamTankId(), Types.OTHER)
        .param("dataConfidence", tank.dataConfidence().name())
        .param("active", tank.active())
        .param("updatedAt", OffsetDateTime.ofInstant(tank.updatedAt(), ZoneOffset.UTC))
        .update();
    return tank;
  }

  @Override
  public Optional<Tank> findById(UUID id) {
    return jdbcClient
        .sql("SELECT * FROM tanks WHERE id = :id")
        .param("id", id)
        .query(this::mapRow)
        .optional();
  }

  @Override
  public Optional<Tank> findByCode(String code) {
    return jdbcClient
        .sql("SELECT * FROM tanks WHERE code = :code")
        .param("code", code)
        .query(this::mapRow)
        .optional();
  }

  @Override
  public List<Tank> findPage(int offset, int limit) {
    return jdbcClient
        .sql("SELECT * FROM tanks ORDER BY code ASC LIMIT :limit OFFSET :offset")
        .param("limit", limit)
        .param("offset", offset)
        .query(this::mapRow)
        .list();
  }

  @Override
  public List<Tank> findAllActive() {
    return jdbcClient
        .sql("SELECT * FROM tanks WHERE active = TRUE ORDER BY code ASC")
        .query(this::mapRow)
        .list();
  }

  @Override
  public long count() {
    return jdbcClient.sql("SELECT COUNT(*) FROM tanks").query(Long.class).single();
  }

  private Tank mapRow(ResultSet rs, int rowNum) throws SQLException {
    Object radiusObj = rs.getObject("radius_meters");
    Object baseAreaObj = rs.getObject("base_area_m2");
    return new Tank(
        rs.getObject("id", UUID.class),
        rs.getString("code"),
        rs.getString("name"),
        TankGeometryType.valueOf(rs.getString("geometry_type")),
        radiusObj != null ? ((Number) radiusObj).doubleValue() : null,
        baseAreaObj != null ? ((Number) baseAreaObj).doubleValue() : null,
        rs.getDouble("max_height_meters"),
        rs.getDouble("max_capacity_m3"),
        rs.getDouble("latitude"),
        rs.getDouble("longitude"),
        rs.getDouble("baseline_inflow_m3h"),
        rs.getDouble("baseline_outflow_m3h"),
        rs.getObject("supply_source_id", UUID.class),
        rs.getObject("upstream_tank_id", UUID.class),
        DataConfidence.valueOf(rs.getString("data_confidence")),
        rs.getBoolean("active"),
        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
        rs.getObject("updated_at", OffsetDateTime.class).toInstant());
  }
}
