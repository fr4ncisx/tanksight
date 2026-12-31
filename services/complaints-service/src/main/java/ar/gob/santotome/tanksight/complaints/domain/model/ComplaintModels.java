package ar.gob.santotome.tanksight.complaints.domain.model;

import java.time.Instant;
import java.util.UUID;

public final class ComplaintModels {

  private ComplaintModels() {}

  public enum ComplaintStatus {
    NEW,
    IN_REVIEW,
    ASSIGNED,
    IN_PROGRESS,
    RESOLVED,
    CLOSED
  }

  public enum AssignmentStatus {
    ASSIGNED,
    IN_PROGRESS,
    RESOLVED
  }

  public record ComplaintCategory(
      UUID id, String code, String name, String description, boolean active, Instant createdAt) {}

  public record Complaint(
      UUID id,
      UUID citizenUserId,
      String customerNumber,
      String addressSnapshot,
      UUID zoneId,
      String zoneCode,
      UUID categoryId,
      String categoryCode,
      String categoryName,
      String description,
      ComplaintStatus status,
      Instant createdAt,
      Instant updatedAt) {}

  public record CrewAssignment(
      UUID id,
      UUID complaintId,
      UUID crewUserId,
      String assignedBy,
      AssignmentStatus status,
      String resolutionNotes,
      Instant createdAt,
      Instant updatedAt,
      String customerNumber,
      String addressSnapshot,
      String zoneCode,
      String categoryName,
      String complaintDescription) {

    public CrewAssignment(
        UUID id,
        UUID complaintId,
        UUID crewUserId,
        String assignedBy,
        AssignmentStatus status,
        String resolutionNotes,
        Instant createdAt,
        Instant updatedAt) {
      this(
          id,
          complaintId,
          crewUserId,
          assignedBy,
          status,
          resolutionNotes,
          createdAt,
          updatedAt,
          null,
          null,
          null,
          null,
          null);
    }
  }

  public record CustomerSnapshot(String customerNumber, String address, String zoneCode) {}

  public record ZoneRef(UUID id, String code, String name) {}

  public record OutboxRecord(
      UUID id,
      String topic,
      String eventKey,
      String eventType,
      String correlationId,
      String payloadJson,
      Instant createdAt,
      Instant publishedAt) {}
}
