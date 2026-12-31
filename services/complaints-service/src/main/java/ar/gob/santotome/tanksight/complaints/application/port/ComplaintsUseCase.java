package ar.gob.santotome.tanksight.complaints.application.port;

import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.Complaint;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ComplaintCategory;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ComplaintStatus;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.CrewAssignment;
import java.util.List;
import java.util.UUID;

public interface ComplaintsUseCase {

  record PagedView<T>(List<T> items, int page, int size, long totalElements) {}

  List<ComplaintCategory> listCategories(boolean activeOnly);

  ComplaintCategory createCategory(String code, String name, String description, boolean active);

  Complaint createComplaint(
      UUID citizenUserId, UUID categoryId, String description, String correlationId);

  PagedView<Complaint> listCitizenComplaints(UUID citizenUserId, int page, int size);

  Complaint getCitizenComplaint(UUID citizenUserId, UUID complaintId);

  PagedView<Complaint> listOperatorComplaints(ComplaintStatus status, int page, int size);

  Complaint markInReview(UUID complaintId, String actorId, String correlationId);

  CrewAssignment assignToCrew(
      UUID complaintId, UUID crewUserId, String actorId, String correlationId);

  Complaint closeComplaint(UUID complaintId, String actorId, String correlationId);

  PagedView<CrewAssignment> listCrewAssignments(UUID crewUserId, int page, int size);

  CrewAssignment startAssignment(UUID assignmentId, UUID crewUserId, String correlationId);

  CrewAssignment resolveAssignment(
      UUID assignmentId, UUID crewUserId, String resolutionNotes, String correlationId);
}
