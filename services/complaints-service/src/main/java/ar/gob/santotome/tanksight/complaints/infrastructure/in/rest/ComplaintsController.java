package ar.gob.santotome.tanksight.complaints.infrastructure.in.rest;

import ar.gob.santotome.tanksight.complaints.application.port.ComplaintsUseCase;
import ar.gob.santotome.tanksight.complaints.application.port.ComplaintsUseCase.PagedView;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.Complaint;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ComplaintCategory;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ComplaintStatus;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.CrewAssignment;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ComplaintsController {

  private final ComplaintsUseCase useCase;

  public ComplaintsController(ComplaintsUseCase useCase) {
    this.useCase = useCase;
  }

  @GetMapping("/public/complaint-categories")
  public List<ComplaintCategory> listPublicCategories() {
    return useCase.listCategories(true);
  }

  @GetMapping("/admin/complaint-categories")
  public List<ComplaintCategory> listAdminCategories() {
    return useCase.listCategories(false);
  }

  @PostMapping("/admin/complaint-categories")
  @ResponseStatus(HttpStatus.CREATED)
  public ComplaintCategory createCategory(@Valid @RequestBody CreateCategoryRequest request) {
    return useCase.createCategory(
        request.code(),
        request.name(),
        request.description(),
        request.active() == null || request.active());
  }

  @PostMapping("/citizen/complaints")
  @ResponseStatus(HttpStatus.CREATED)
  public Complaint createComplaint(
      Authentication auth,
      @Valid @RequestBody CreateComplaintRequest request,
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    return useCase.createComplaint(
        UUID.fromString(auth.getName()),
        request.categoryId(),
        request.description(),
        correlationId);
  }

  @GetMapping("/citizen/complaints")
  public PagedView<Complaint> listMyComplaints(
      Authentication auth,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return useCase.listCitizenComplaints(UUID.fromString(auth.getName()), page, size);
  }

  @GetMapping("/citizen/complaints/{complaintId}")
  public Complaint getMyComplaint(Authentication auth, @PathVariable UUID complaintId) {
    return useCase.getCitizenComplaint(UUID.fromString(auth.getName()), complaintId);
  }

  @GetMapping("/operator/complaints")
  public PagedView<Complaint> listOperatorComplaints(
      @RequestParam(required = false) ComplaintStatus status,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return useCase.listOperatorComplaints(status, page, size);
  }

  @PatchMapping("/operator/complaints/{complaintId}")
  public ResponseEntity<?> updateComplaint(
      Authentication auth,
      @PathVariable UUID complaintId,
      @Valid @RequestBody UpdateComplaintRequest request,
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    return switch (request.action()) {
      case REVIEW -> ResponseEntity.ok(useCase.markInReview(complaintId, auth.getName(), correlationId));
      case ASSIGN -> {
        if (request.crewUserId() == null) {
          yield ResponseEntity.badRequest().build();
        }
        yield ResponseEntity.ok(
            useCase.assignToCrew(complaintId, request.crewUserId(), auth.getName(), correlationId));
      }
      case CLOSE -> ResponseEntity.ok(useCase.closeComplaint(complaintId, auth.getName(), correlationId));
    };
  }

  @GetMapping("/crew/assignments")
  public PagedView<CrewAssignment> listMyAssignments(
      Authentication auth,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return useCase.listCrewAssignments(UUID.fromString(auth.getName()), page, size);
  }

  @PatchMapping("/crew/assignments/{assignmentId}")
  public CrewAssignment updateAssignment(
      Authentication auth,
      @PathVariable UUID assignmentId,
      @Valid @RequestBody UpdateAssignmentRequest request,
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    return switch (request.action()) {
      case START ->
          useCase.startAssignment(assignmentId, UUID.fromString(auth.getName()), correlationId);
      case RESOLVE ->
          useCase.resolveAssignment(
              assignmentId,
              UUID.fromString(auth.getName()),
              request.resolutionNotes(),
              correlationId);
    };
  }

  public record CreateCategoryRequest(
      @NotBlank @Size(min = 2, max = 48) String code,
      @NotBlank @Size(min = 2, max = 120) String name,
      @NotBlank @Size(min = 3, max = 300) String description,
      Boolean active) {}

  public record CreateComplaintRequest(
      @NotNull UUID categoryId, @NotBlank @Size(min = 5, max = 1000) String description) {}

  public enum ComplaintAction {
    REVIEW,
    ASSIGN,
    CLOSE
  }

  public record UpdateComplaintRequest(@NotNull ComplaintAction action, UUID crewUserId) {}

  public enum AssignmentAction {
    START,
    RESOLVE
  }

  public record UpdateAssignmentRequest(
      @NotNull AssignmentAction action, @Size(max = 1000) String resolutionNotes) {}
}
