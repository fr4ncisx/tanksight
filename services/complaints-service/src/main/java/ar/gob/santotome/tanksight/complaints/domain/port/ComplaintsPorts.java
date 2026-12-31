package ar.gob.santotome.tanksight.complaints.domain.port;

import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.Complaint;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ComplaintCategory;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ComplaintStatus;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.CrewAssignment;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.CustomerSnapshot;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.OutboxRecord;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ZoneRef;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class ComplaintsPorts {

  private ComplaintsPorts() {}

  public interface CategoryRepositoryPort {
    ComplaintCategory save(ComplaintCategory category);

    Optional<ComplaintCategory> findById(UUID id);

    Optional<ComplaintCategory> findByCode(String code);

    List<ComplaintCategory> findAll(boolean activeOnly);

    long count();
  }

  public interface ComplaintRepositoryPort {
    Complaint save(Complaint complaint);

    Complaint update(Complaint complaint);

    Optional<Complaint> findById(UUID id);

    List<Complaint> findByCitizen(UUID citizenUserId, int offset, int limit);

    long countByCitizen(UUID citizenUserId);

    List<Complaint> findPage(ComplaintStatus status, int offset, int limit);

    long count(ComplaintStatus status);

    void appendAudit(
        UUID complaintId, String actorId, ComplaintStatus from, ComplaintStatus to, Instant at);
  }

  public interface AssignmentRepositoryPort {
    CrewAssignment save(CrewAssignment assignment);

    CrewAssignment update(CrewAssignment assignment);

    Optional<CrewAssignment> findById(UUID id);

    Optional<CrewAssignment> findByComplaintId(UUID complaintId);

    List<CrewAssignment> findByCrew(UUID crewUserId, int offset, int limit);

    long countByCrew(UUID crewUserId);
  }

  public interface CustomerProfileClientPort {
    Optional<CustomerSnapshot> findByUserId(UUID userId);
  }

  public interface ZoneLookupClientPort {
    Optional<ZoneRef> findByCode(String zoneCode);
  }

  public interface ComplaintsOutboxPort {
    void appendComplaintChanged(
        Complaint complaint, String action, String correlationId, Instant occurredAt);

    List<OutboxRecord> claimBatch(int batchSize);

    void markPublished(UUID outboxId, Instant publishedAt);

    default int purgePublishedBefore(Instant cutoff, int batchSize) {
      return 0;
    }
  }
}
