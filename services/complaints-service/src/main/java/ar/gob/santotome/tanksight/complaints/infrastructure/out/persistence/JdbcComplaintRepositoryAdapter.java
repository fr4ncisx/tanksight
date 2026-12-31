package ar.gob.santotome.tanksight.complaints.infrastructure.out.persistence;

import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.Complaint;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ComplaintStatus;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.ComplaintRepositoryPort;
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
public class JdbcComplaintRepositoryAdapter implements ComplaintRepositoryPort {

  private final JdbcClient jdbcClient;

  public JdbcComplaintRepositoryAdapter(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public Complaint save(Complaint c) {
    jdbcClient
        .sql(
            """
            INSERT INTO complaints
              (id, citizen_user_id, customer_number, address_snapshot, zone_id, zone_code,
               category_id, category_code, category_name, description, status, created_at, updated_at)
            VALUES
              (:id, :citizenUserId, :customerNumber, :addressSnapshot, :zoneId, :zoneCode,
               :categoryId, :categoryCode, :categoryName, :description, :status, :createdAt, :updatedAt)
            """)
        .param("id", c.id())
        .param("citizenUserId", c.citizenUserId())
        .param("customerNumber", c.customerNumber())
        .param("addressSnapshot", c.addressSnapshot())
        .param("zoneId", c.zoneId())
        .param("zoneCode", c.zoneCode())
        .param("categoryId", c.categoryId())
        .param("categoryCode", c.categoryCode())
        .param("categoryName", c.categoryName())
        .param("description", c.description())
        .param("status", c.status().name())
        .param("createdAt", OffsetDateTime.ofInstant(c.createdAt(), ZoneOffset.UTC))
        .param("updatedAt", OffsetDateTime.ofInstant(c.updatedAt(), ZoneOffset.UTC))
        .update();
    return c;
  }

  @Override
  public Complaint update(Complaint c) {
    jdbcClient
        .sql("UPDATE complaints SET status = :status, updated_at = :updatedAt WHERE id = :id")
        .param("id", c.id())
        .param("status", c.status().name())
        .param("updatedAt", OffsetDateTime.ofInstant(c.updatedAt(), ZoneOffset.UTC))
        .update();
    return c;
  }

  @Override
  public Optional<Complaint> findById(UUID id) {
    return jdbcClient
        .sql("SELECT * FROM complaints WHERE id = :id")
        .param("id", id)
        .query(this::mapRow)
        .optional();
  }

  @Override
  public List<Complaint> findByCitizen(UUID citizenUserId, int offset, int limit) {
    return jdbcClient
        .sql(
            """
            SELECT * FROM complaints
            WHERE citizen_user_id = :citizenUserId
            ORDER BY created_at DESC
            LIMIT :limit OFFSET :offset
            """)
        .param("citizenUserId", citizenUserId)
        .param("limit", limit)
        .param("offset", offset)
        .query(this::mapRow)
        .list();
  }

  @Override
  public long countByCitizen(UUID citizenUserId) {
    return jdbcClient
        .sql("SELECT COUNT(*) FROM complaints WHERE citizen_user_id = :citizenUserId")
        .param("citizenUserId", citizenUserId)
        .query(Long.class)
        .single();
  }

  @Override
  public List<Complaint> findPage(ComplaintStatus status, int offset, int limit) {
    if (status != null) {
      return jdbcClient
          .sql(
              """
              SELECT * FROM complaints
              WHERE status = :status
              ORDER BY created_at DESC
              LIMIT :limit OFFSET :offset
              """)
          .param("status", status.name())
          .param("limit", limit)
          .param("offset", offset)
          .query(this::mapRow)
          .list();
    }
    return jdbcClient
        .sql("SELECT * FROM complaints ORDER BY created_at DESC LIMIT :limit OFFSET :offset")
        .param("limit", limit)
        .param("offset", offset)
        .query(this::mapRow)
        .list();
  }

  @Override
  public long count(ComplaintStatus status) {
    if (status != null) {
      return jdbcClient
          .sql("SELECT COUNT(*) FROM complaints WHERE status = :status")
          .param("status", status.name())
          .query(Long.class)
          .single();
    }
    return jdbcClient.sql("SELECT COUNT(*) FROM complaints").query(Long.class).single();
  }

  @Override
  public void appendAudit(
      UUID complaintId, String actorId, ComplaintStatus from, ComplaintStatus to, Instant at) {
    jdbcClient
        .sql(
            """
            INSERT INTO complaint_audit_log (id, complaint_id, actor_id, from_status, to_status, occurred_at)
            VALUES (:id, :complaintId, :actorId, :fromStatus, :toStatus, :occurredAt)
            """)
        .param("id", UUID.randomUUID())
        .param("complaintId", complaintId)
        .param("actorId", actorId)
        .param("fromStatus", from != null ? from.name() : null, Types.VARCHAR)
        .param("toStatus", to.name())
        .param("occurredAt", OffsetDateTime.ofInstant(at, ZoneOffset.UTC))
        .update();
  }

  private Complaint mapRow(ResultSet rs, int rowNum) throws SQLException {
    return new Complaint(
        rs.getObject("id", UUID.class),
        rs.getObject("citizen_user_id", UUID.class),
        rs.getString("customer_number"),
        rs.getString("address_snapshot"),
        rs.getObject("zone_id", UUID.class),
        rs.getString("zone_code"),
        rs.getObject("category_id", UUID.class),
        rs.getString("category_code"),
        rs.getString("category_name"),
        rs.getString("description"),
        ComplaintStatus.valueOf(rs.getString("status")),
        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
        rs.getObject("updated_at", OffsetDateTime.class).toInstant());
  }
}
