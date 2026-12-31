package ar.gob.santotome.tanksight.complaints.infrastructure.out.persistence;

import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ComplaintCategory;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.CategoryRepositoryPort;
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
public class JdbcCategoryRepositoryAdapter implements CategoryRepositoryPort {

  private final JdbcClient jdbcClient;

  public JdbcCategoryRepositoryAdapter(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public ComplaintCategory save(ComplaintCategory c) {
    jdbcClient
        .sql(
            """
            INSERT INTO complaint_categories (id, code, name, description, active, created_at)
            VALUES (:id, :code, :name, :description, :active, :createdAt)
            """)
        .param("id", c.id())
        .param("code", c.code())
        .param("name", c.name())
        .param("description", c.description())
        .param("active", c.active())
        .param("createdAt", OffsetDateTime.ofInstant(c.createdAt(), ZoneOffset.UTC))
        .update();
    return c;
  }

  @Override
  public Optional<ComplaintCategory> findById(UUID id) {
    return jdbcClient
        .sql("SELECT * FROM complaint_categories WHERE id = :id")
        .param("id", id)
        .query(this::mapRow)
        .optional();
  }

  @Override
  public Optional<ComplaintCategory> findByCode(String code) {
    return jdbcClient
        .sql("SELECT * FROM complaint_categories WHERE code = :code")
        .param("code", code)
        .query(this::mapRow)
        .optional();
  }

  @Override
  public List<ComplaintCategory> findAll(boolean activeOnly) {
    String sql =
        activeOnly
            ? "SELECT * FROM complaint_categories WHERE active = TRUE ORDER BY name ASC"
            : "SELECT * FROM complaint_categories ORDER BY name ASC";
    return jdbcClient.sql(sql).query(this::mapRow).list();
  }

  @Override
  public long count() {
    return jdbcClient.sql("SELECT COUNT(*) FROM complaint_categories").query(Long.class).single();
  }

  private ComplaintCategory mapRow(ResultSet rs, int rowNum) throws SQLException {
    return new ComplaintCategory(
        rs.getObject("id", UUID.class),
        rs.getString("code"),
        rs.getString("name"),
        rs.getString("description"),
        rs.getBoolean("active"),
        rs.getObject("created_at", OffsetDateTime.class).toInstant());
  }
}
