package ar.gob.santotome.tanksight.complaints.application.usecase;

import ar.gob.santotome.tanksight.complaints.application.port.ComplaintsUseCase;
import ar.gob.santotome.tanksight.complaints.domain.exception.ComplaintsDomainException;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.AssignmentStatus;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.Complaint;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ComplaintCategory;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ComplaintStatus;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.CrewAssignment;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.CustomerSnapshot;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ZoneRef;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.AssignmentRepositoryPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.CategoryRepositoryPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.ComplaintRepositoryPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.ComplaintsOutboxPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.CustomerProfileClientPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.ZoneLookupClientPort;
import ar.gob.santotome.tanksight.complaints.domain.service.ComplaintStateMachine;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

public class ComplaintsApplicationService implements ComplaintsUseCase {

  private final CategoryRepositoryPort categoryRepository;
  private final ComplaintRepositoryPort complaintRepository;
  private final AssignmentRepositoryPort assignmentRepository;
  private final CustomerProfileClientPort customerProfileClient;
  private final ZoneLookupClientPort zoneLookupClient;
  private final ComplaintsOutboxPort outboxPort;
  private final Clock clock;
  private final int maxPageSize;

  public ComplaintsApplicationService(
      CategoryRepositoryPort categoryRepository,
      ComplaintRepositoryPort complaintRepository,
      AssignmentRepositoryPort assignmentRepository,
      CustomerProfileClientPort customerProfileClient,
      ZoneLookupClientPort zoneLookupClient,
      ComplaintsOutboxPort outboxPort,
      Clock clock,
      int maxPageSize) {
    this.categoryRepository = categoryRepository;
    this.complaintRepository = complaintRepository;
    this.assignmentRepository = assignmentRepository;
    this.customerProfileClient = customerProfileClient;
    this.zoneLookupClient = zoneLookupClient;
    this.outboxPort = outboxPort;
    this.clock = clock;
    this.maxPageSize = maxPageSize;
  }

  @Override
  public List<ComplaintCategory> listCategories(boolean activeOnly) {
    return categoryRepository.findAll(activeOnly);
  }

  @Override
  @Transactional
  public ComplaintCategory createCategory(
      String code, String name, String description, boolean active) {
    String normalized = code.trim().toUpperCase();
    if (categoryRepository.findByCode(normalized).isPresent()) {
      throw new ComplaintsDomainException(
          "CATEGORY_CODE_CONFLICT", "Complaint category code already exists", 409);
    }
    Instant now = Instant.now(clock);
    return categoryRepository.save(
        new ComplaintCategory(
            UUID.randomUUID(), normalized, name.trim(), description.trim(), active, now));
  }

  @Override
  @Transactional
  public Complaint createComplaint(
      UUID citizenUserId, UUID categoryId, String description, String correlationId) {
    if (description == null || description.isBlank()) {
      throw new ComplaintsDomainException(
          "INVALID_DESCRIPTION", "Complaint description is required", 400);
    }
    ComplaintCategory category =
        categoryRepository
            .findById(categoryId)
            .filter(ComplaintCategory::active)
            .orElseThrow(
                () ->
                    new ComplaintsDomainException(
                        "CATEGORY_NOT_FOUND", "Active complaint category not found", 404));

    CustomerSnapshot profile =
        customerProfileClient
            .findByUserId(citizenUserId)
            .orElseThrow(
                () ->
                    new ComplaintsDomainException(
                        "CUSTOMER_PROFILE_NOT_FOUND",
                        "Citizen account has no linked commercial profile",
                        422));

    ZoneRef zone =
        zoneLookupClient
            .findByCode(profile.zoneCode())
            .orElseThrow(
                () ->
                    new ComplaintsDomainException(
                        "ZONE_NOT_FOUND", "Zone for customer profile was not found", 422));

    Instant now = Instant.now(clock);
    Complaint saved =
        complaintRepository.save(
            new Complaint(
                UUID.randomUUID(),
                citizenUserId,
                profile.customerNumber(),
                profile.address(),
                zone.id(),
                zone.code(),
                category.id(),
                category.code(),
                category.name(),
                description.trim(),
                ComplaintStatus.NEW,
                now,
                now));
    complaintRepository.appendAudit(
        saved.id(), citizenUserId.toString(), null, ComplaintStatus.NEW, now);
    outboxPort.appendComplaintChanged(saved, "CREATED", normalizeCorr(correlationId), now);
    return saved;
  }

  @Override
  public PagedView<Complaint> listCitizenComplaints(UUID citizenUserId, int page, int size) {
    int safePage = Math.max(0, page);
    int safeSize = clampSize(size);
    List<Complaint> items =
        complaintRepository.findByCitizen(citizenUserId, safePage * safeSize, safeSize);
    long total = complaintRepository.countByCitizen(citizenUserId);
    return new PagedView<>(items, safePage, safeSize, total);
  }

  @Override
  public Complaint getCitizenComplaint(UUID citizenUserId, UUID complaintId) {
    return complaintRepository
        .findById(complaintId)
        .filter(c -> c.citizenUserId().equals(citizenUserId))
        .orElseThrow(
            () -> new ComplaintsDomainException("COMPLAINT_NOT_FOUND", "Complaint not found", 404));
  }

  @Override
  public PagedView<Complaint> listOperatorComplaints(ComplaintStatus status, int page, int size) {
    int safePage = Math.max(0, page);
    int safeSize = clampSize(size);
    List<Complaint> items = complaintRepository.findPage(status, safePage * safeSize, safeSize);
    long total = complaintRepository.count(status);
    return new PagedView<>(items, safePage, safeSize, total);
  }

  @Override
  @Transactional
  public Complaint markInReview(UUID complaintId, String actorId, String correlationId) {
    return transitionComplaint(complaintId, ComplaintStatus.IN_REVIEW, actorId, correlationId);
  }

  @Override
  @Transactional
  public CrewAssignment assignToCrew(
      UUID complaintId, UUID crewUserId, String actorId, String correlationId) {
    Complaint complaint =
        complaintRepository
            .findById(complaintId)
            .orElseThrow(
                () ->
                    new ComplaintsDomainException(
                        "COMPLAINT_NOT_FOUND", "Complaint not found", 404));
    ComplaintStateMachine.requireComplaintTransition(complaint.status(), ComplaintStatus.ASSIGNED);
    if (assignmentRepository.findByComplaintId(complaintId).isPresent()) {
      throw new ComplaintsDomainException(
          "ALREADY_ASSIGNED", "Complaint is already assigned to a crew", 409);
    }
    Instant now = Instant.now(clock);
    Complaint updated =
        complaintRepository.update(withStatus(complaint, ComplaintStatus.ASSIGNED, now));
    complaintRepository.appendAudit(
        complaint.id(), actorId, complaint.status(), ComplaintStatus.ASSIGNED, now);
    outboxPort.appendComplaintChanged(updated, "UPDATED", normalizeCorr(correlationId), now);
    return assignmentRepository.save(
        new CrewAssignment(
            UUID.randomUUID(),
            complaint.id(),
            crewUserId,
            actorId,
            AssignmentStatus.ASSIGNED,
            null,
            now,
            now,
            complaint.customerNumber(),
            complaint.addressSnapshot(),
            complaint.zoneCode(),
            complaint.categoryName(),
            complaint.description()));
  }

  @Override
  @Transactional
  public Complaint closeComplaint(UUID complaintId, String actorId, String correlationId) {
    return transitionComplaint(complaintId, ComplaintStatus.CLOSED, actorId, correlationId);
  }

  @Override
  public PagedView<CrewAssignment> listCrewAssignments(UUID crewUserId, int page, int size) {
    int safePage = Math.max(0, page);
    int safeSize = clampSize(size);
    List<CrewAssignment> items =
        assignmentRepository.findByCrew(crewUserId, safePage * safeSize, safeSize);
    long total = assignmentRepository.countByCrew(crewUserId);
    return new PagedView<>(items, safePage, safeSize, total);
  }

  @Override
  @Transactional
  public CrewAssignment startAssignment(UUID assignmentId, UUID crewUserId, String correlationId) {
    CrewAssignment existing = requireOwnedAssignment(assignmentId, crewUserId);
    ComplaintStateMachine.requireAssignmentTransition(
        existing.status(), AssignmentStatus.IN_PROGRESS);
    Instant now = Instant.now(clock);
    CrewAssignment updated =
        assignmentRepository.update(
            new CrewAssignment(
                existing.id(),
                existing.complaintId(),
                existing.crewUserId(),
                existing.assignedBy(),
                AssignmentStatus.IN_PROGRESS,
                existing.resolutionNotes(),
                existing.createdAt(),
                now,
                existing.customerNumber(),
                existing.addressSnapshot(),
                existing.zoneCode(),
                existing.categoryName(),
                existing.complaintDescription()));
    transitionComplaint(
        existing.complaintId(), ComplaintStatus.IN_PROGRESS, crewUserId.toString(), correlationId);
    return updated;
  }

  @Override
  @Transactional
  public CrewAssignment resolveAssignment(
      UUID assignmentId, UUID crewUserId, String resolutionNotes, String correlationId) {
    CrewAssignment existing = requireOwnedAssignment(assignmentId, crewUserId);
    ComplaintStateMachine.requireAssignmentTransition(existing.status(), AssignmentStatus.RESOLVED);
    Instant now = Instant.now(clock);
    CrewAssignment updated =
        assignmentRepository.update(
            new CrewAssignment(
                existing.id(),
                existing.complaintId(),
                existing.crewUserId(),
                existing.assignedBy(),
                AssignmentStatus.RESOLVED,
                resolutionNotes != null ? resolutionNotes.trim() : null,
                existing.createdAt(),
                now,
                existing.customerNumber(),
                existing.addressSnapshot(),
                existing.zoneCode(),
                existing.categoryName(),
                existing.complaintDescription()));
    transitionComplaint(
        existing.complaintId(), ComplaintStatus.RESOLVED, crewUserId.toString(), correlationId);
    return updated;
  }

  private CrewAssignment requireOwnedAssignment(UUID assignmentId, UUID crewUserId) {
    return assignmentRepository
        .findById(assignmentId)
        .filter(a -> a.crewUserId().equals(crewUserId))
        .orElseThrow(
            () ->
                new ComplaintsDomainException(
                    "ASSIGNMENT_NOT_FOUND", "Assignment not found", 404));
  }

  private Complaint transitionComplaint(
      UUID complaintId, ComplaintStatus target, String actorId, String correlationId) {
    Complaint existing =
        complaintRepository
            .findById(complaintId)
            .orElseThrow(
                () ->
                    new ComplaintsDomainException(
                        "COMPLAINT_NOT_FOUND", "Complaint not found", 404));
    ComplaintStateMachine.requireComplaintTransition(existing.status(), target);
    Instant now = Instant.now(clock);
    Complaint updated = complaintRepository.update(withStatus(existing, target, now));
    complaintRepository.appendAudit(existing.id(), actorId, existing.status(), target, now);
    outboxPort.appendComplaintChanged(updated, "UPDATED", normalizeCorr(correlationId), now);
    return updated;
  }

  private static Complaint withStatus(Complaint c, ComplaintStatus status, Instant updatedAt) {
    return new Complaint(
        c.id(),
        c.citizenUserId(),
        c.customerNumber(),
        c.addressSnapshot(),
        c.zoneId(),
        c.zoneCode(),
        c.categoryId(),
        c.categoryCode(),
        c.categoryName(),
        c.description(),
        status,
        c.createdAt(),
        updatedAt);
  }

  private int clampSize(int requested) {
    if (requested < 1) {
      return Math.min(20, maxPageSize);
    }
    return Math.min(requested, maxPageSize);
  }

  private static String normalizeCorr(String corr) {
    return (corr == null || corr.isBlank()) ? UUID.randomUUID().toString() : corr.trim();
  }
}
