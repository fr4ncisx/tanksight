package ar.gob.santotome.tanksight.network.infrastructure.out.persistence;

import ar.gob.santotome.tanksight.network.domain.exception.NetworkDomainException;
import ar.gob.santotome.tanksight.network.domain.model.Zone;
import ar.gob.santotome.tanksight.network.domain.port.ZoneRepositoryPort;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcZoneRepositoryAdapter implements ZoneRepositoryPort {

  private final JdbcClient jdbcClient;

  public JdbcZoneRepositoryAdapter(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public Zone save(Zone zone) {
    validatePostGisPolygon(zone.polygonGeoJson());
    jdbcClient
        .sql(
            """
            INSERT INTO zones
              (id, code, name, tank_id, polygon, active, created_at, updated_at)
            VALUES
              (:id, :code, :name, :tankId, ST_SetSRID(ST_GeomFromGeoJSON(:polygonGeoJson), 4326), :active, :createdAt, :updatedAt)
            """)
        .param("id", zone.id())
        .param("code", zone.code())
        .param("name", zone.name())
        .param("tankId", zone.tankId())
        .param("polygonGeoJson", zone.polygonGeoJson())
        .param("active", zone.active())
        .param("createdAt", OffsetDateTime.ofInstant(zone.createdAt(), ZoneOffset.UTC))
        .param("updatedAt", OffsetDateTime.ofInstant(zone.updatedAt(), ZoneOffset.UTC))
        .update();
    return findById(zone.id()).orElse(zone);
  }

  @Override
  public Zone update(Zone zone) {
    validatePostGisPolygon(zone.polygonGeoJson());
    jdbcClient
        .sql(
            """
            UPDATE zones
            SET name = :name,
                tank_id = :tankId,
                polygon = ST_SetSRID(ST_GeomFromGeoJSON(:polygonGeoJson), 4326),
                active = :active,
                updated_at = :updatedAt
            WHERE id = :id
            """)
        .param("id", zone.id())
        .param("name", zone.name())
        .param("tankId", zone.tankId())
        .param("polygonGeoJson", zone.polygonGeoJson())
        .param("active", zone.active())
        .param("updatedAt", OffsetDateTime.ofInstant(zone.updatedAt(), ZoneOffset.UTC))
        .update();
    return findById(zone.id()).orElse(zone);
  }

  @Override
  public Optional<Zone> findById(UUID id) {
    return jdbcClient
        .sql(
            """
            SELECT id, code, name, tank_id, ST_AsGeoJSON(polygon) AS polygon_geojson, active, created_at, updated_at
            FROM zones
            WHERE id = :id
            """)
        .param("id", id)
        .query(this::mapRow)
        .optional();
  }

  @Override
  public Optional<Zone> findByCode(String code) {
    return jdbcClient
        .sql(
            """
            SELECT id, code, name, tank_id, ST_AsGeoJSON(polygon) AS polygon_geojson, active, created_at, updated_at
            FROM zones
            WHERE code = :code
            """)
        .param("code", code)
        .query(this::mapRow)
        .optional();
  }

  @Override
  public List<Zone> findPage(int offset, int limit) {
    return jdbcClient
        .sql(
            """
            SELECT id, code, name, tank_id, ST_AsGeoJSON(polygon) AS polygon_geojson, active, created_at, updated_at
            FROM zones
            ORDER BY code ASC
            LIMIT :limit OFFSET :offset
            """)
        .param("limit", limit)
        .param("offset", offset)
        .query(this::mapRow)
        .list();
  }

  @Override
  public List<Zone> findAllActive() {
    return jdbcClient
        .sql(
            """
            SELECT id, code, name, tank_id, ST_AsGeoJSON(polygon) AS polygon_geojson, active, created_at, updated_at
            FROM zones
            WHERE active = TRUE
            ORDER BY code ASC
            """)
        .query(this::mapRow)
        .list();
  }

  @Override
  public long count() {
    return jdbcClient.sql("SELECT COUNT(*) FROM zones").query(Long.class).single();
  }

  private void validatePostGisPolygon(String geoJson) {
    try {
      Boolean valid =
          jdbcClient
              .sql(
                  """
                  SELECT ST_IsValid(g)
                     AND GeometryType(g) = 'POLYGON'
                     AND ST_Area(g) > 0
                  FROM (SELECT ST_SetSRID(ST_GeomFromGeoJSON(:geoJson), 4326) AS g) sub
                  """)
              .param("geoJson", geoJson)
              .query(Boolean.class)
              .single();
      if (!Boolean.TRUE.equals(valid)) {
        throw new NetworkDomainException(
            "INVALID_ZONE_POLYGON", "Polygon failed PostGIS validity check", 400);
      }
    } catch (DataAccessException ex) {
      throw new NetworkDomainException(
          "INVALID_ZONE_POLYGON", "Malformed GeoJSON polygon geometry", 400);
    }
  }

  private Zone mapRow(ResultSet rs, int rowNum) throws SQLException {
    return new Zone(
        rs.getObject("id", UUID.class),
        rs.getString("code"),
        rs.getString("name"),
        rs.getObject("tank_id", UUID.class),
        rs.getString("polygon_geojson"),
        rs.getBoolean("active"),
        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
        rs.getObject("updated_at", OffsetDateTime.class).toInstant());
  }
}
