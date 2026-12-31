package ar.gob.santotome.tanksight.complaints.infrastructure.out.persistence;

import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.AssignmentStatus;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.CrewAssignment;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.AssignmentRepositoryPort;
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
public class JdbcAssignmentRepositoryAdapter implements AssignmentRepositoryPort {

  private final JdbcClient jdbcClient;

  public JdbcAssignmentRepositoryAdapter(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public CrewAssignment save(CrewAssignment a) {
    jdbcClient
        .sql(
            """
            INSERT INTO crew_assignments
              (id, complaint_id, crew_user_id, assigned_by, status, resolution_notes, created_at, updated_at)
            VALUES
              (:id, :complaintId, :crewUserId, :assignedBy, :status, :resolutionNotes, :createdAt, :updatedAt)
            """)
        .param("id", a.id())
        .param("complaintId", a.complaintId())
        .param("crewUserId", a.crewUserId())
        .param("assignedBy", a.assignedBy())
        .param("status", a.status().name())
        .param("resolutionNotes", a.resolutionNotes(), Types.VARCHAR)
        .param("createdAt", OffsetDateTime.ofInstant(a.createdAt(), ZoneOffset.UTC))
        .param("updatedAt", OffsetDateTime.ofInstant(a.updatedAt(), ZoneOffset.UTC))
        .update();
    return a;
  }

  @Override
  public CrewAssignment update(CrewAssignment a) {
    jdbcClient
        .sql(
            """
            UPDATE crew_assignments
            SET status = :status,
                resolution_notes = :resolutionNotes,
                updated_at = :updatedAt
            WHERE id = :id
            """)
        .param("id", a.id())
        .param("status", a.status().name())
        .param("resolutionNotes", a.resolutionNotes(), Types.VARCHAR)
        .param("updatedAt", OffsetDateTime.ofInstant(a.updatedAt(), ZoneOffset.UTC))
        .update();
    return a;
  }

  private static final String SELECT_WITH_COMPLAINT =
      """
      SELECT ca.id, ca.complaint_id, ca.crew_user_id, ca.assigned_by, ca.status,
             ca.resolution_notes, ca.created_at, ca.updated_at,
             c.customer_number, c.address_snapshot, c.zone_code,
             c.category_name, c.description AS complaint_description
      FROM crew_assignments ca
      INNER JOIN complaints c ON c.id = ca.complaint_id
      """;

  @Override
  public Optional<CrewAssignment> findById(UUID id) {
    return jdbcClient
        .sql(SELECT_WITH_COMPLAINT + " WHERE ca.id = :id")
        .param("id", id)
        .query(this::mapRow)
        .optional();
  }

  @Override
  public Optional<CrewAssignment> findByComplaintId(UUID complaintId) {
    return jdbcClient
        .sql(SELECT_WITH_COMPLAINT + " WHERE ca.complaint_id = :complaintId")
        .param("complaintId", complaintId)
        .query(this::mapRow)
        .optional();
  }

  @Override
  public List<CrewAssignment> findByCrew(UUID crewUserId, int offset, int limit) {
    return jdbcClient
        .sql(
            SELECT_WITH_COMPLAINT
                + """
                WHERE ca.crew_user_id = :crewUserId
                ORDER BY ca.created_at DESC
                LIMIT :limit OFFSET :offset
                """)
        .param("crewUserId", crewUserId)
        .param("limit", limit)
        .param("offset", offset)
        .query(this::mapRow)
        .list();
  }

  @Override
  public long countByCrew(UUID crewUserId) {
    return jdbcClient
        .sql("SELECT COUNT(*) FROM crew_assignments WHERE crew_user_id = :crewUserId")
        .param("crewUserId", crewUserId)
        .query(Long.class)
        .single();
  }

  private CrewAssignment mapRow(ResultSet rs, int rowNum) throws SQLException {
    return new CrewAssignment(
        rs.getObject("id", UUID.class),
        rs.getObject("complaint_id", UUID.class),
        rs.getObject("crew_user_id", UUID.class),
        rs.getString("assigned_by"),
        AssignmentStatus.valueOf(rs.getString("status")),
        rs.getString("resolution_notes"),
        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
        rs.getObject("updated_at", OffsetDateTime.class).toInstant(),
        rs.getString("customer_number"),
        rs.getString("address_snapshot"),
        rs.getString("zone_code"),
        rs.getString("category_name"),
        rs.getString("complaint_description"));
  }
}
