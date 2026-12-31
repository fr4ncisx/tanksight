package ar.gob.santotome.tanksight.complaints.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ar.gob.santotome.tanksight.complaints.domain.exception.ComplaintsDomainException;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.AssignmentStatus;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.Complaint;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ComplaintCategory;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ComplaintStatus;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.CrewAssignment;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.CustomerSnapshot;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.AssignmentRepositoryPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.CategoryRepositoryPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.ComplaintRepositoryPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.ComplaintsOutboxPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.CustomerProfileClientPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.ZoneLookupClientPort;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ComplaintsApplicationServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-25T12:00:00Z");
  private final CategoryRepositoryPort categoryRepo = mock(CategoryRepositoryPort.class);
  private final ComplaintRepositoryPort complaintRepo = mock(ComplaintRepositoryPort.class);
  private final AssignmentRepositoryPort assignmentRepo = mock(AssignmentRepositoryPort.class);
  private final CustomerProfileClientPort customerClient = mock(CustomerProfileClientPort.class);
  private final ZoneLookupClientPort zoneClient = mock(ZoneLookupClientPort.class);
  private final ComplaintsOutboxPort outbox = mock(ComplaintsOutboxPort.class);
  private final ComplaintsApplicationService service =
      new ComplaintsApplicationService(
          categoryRepo,
          complaintRepo,
          assignmentRepo,
          customerClient,
          zoneClient,
          outbox,
          Clock.fixed(NOW, ZoneOffset.UTC),
          20);

  @Test
  void enforcesCategoryConflictValidationMissingProfileAndMissingZone() {
    when(categoryRepo.findByCode("NO_WATER"))
        .thenReturn(Optional.of(new ComplaintCategory(UUID.randomUUID(), "NO_WATER", "Sin agua", "d", true, NOW)));
    assertThatThrownBy(() -> service.createCategory("no_water", "Sin agua", "d", true))
        .isInstanceOf(ComplaintsDomainException.class)
        .extracting("httpStatus")
        .isEqualTo(409);

    when(categoryRepo.findByCode("LOW_PRESSURE")).thenReturn(Optional.empty());
    when(categoryRepo.save(any())).thenAnswer(i -> i.getArgument(0));
    assertThat(service.createCategory(" low_pressure ", " Baja ", " Desc ", true).code())
        .isEqualTo("LOW_PRESSURE");

    UUID citizenId = UUID.randomUUID();
    UUID catId = UUID.randomUUID();
    assertThatThrownBy(() -> service.createComplaint(citizenId, catId, "   ", null))
        .isInstanceOf(ComplaintsDomainException.class)
        .extracting("httpStatus")
        .isEqualTo(400);

    when(categoryRepo.findById(catId)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.createComplaint(citizenId, catId, "Sin agua", null))
        .isInstanceOf(ComplaintsDomainException.class)
        .extracting("httpStatus")
        .isEqualTo(404);

    when(categoryRepo.findById(catId))
        .thenReturn(Optional.of(new ComplaintCategory(catId, "LOW", "Baja", "d", true, NOW)));
    when(customerClient.findByUserId(citizenId)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.createComplaint(citizenId, catId, "Sin agua", null))
        .isInstanceOf(ComplaintsDomainException.class)
        .extracting("httpStatus")
        .isEqualTo(422);

    when(customerClient.findByUserId(citizenId))
        .thenReturn(Optional.of(new CustomerSnapshot("ST-1", "Addr", "Z-1")));
    when(zoneClient.findByCode("Z-1")).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.createComplaint(citizenId, catId, "Sin agua", null))
        .isInstanceOf(ComplaintsDomainException.class)
        .extracting("httpStatus")
        .isEqualTo(422);
  }

  @Test
  void enforcesDuplicateAssignmentOwnershipAndPaginationClamping() {
    UUID complaintId = UUID.randomUUID();
    UUID crewId = UUID.randomUUID();
    UUID otherCrew = UUID.randomUUID();
    UUID assignmentId = UUID.randomUUID();

    Complaint existing =
        new Complaint(
            complaintId, UUID.randomUUID(), "ST-1", "Addr", UUID.randomUUID(), "Z-1",
            UUID.randomUUID(), "LOW", "Baja", "desc", ComplaintStatus.NEW, NOW, NOW);
    when(complaintRepo.findById(complaintId)).thenReturn(Optional.of(existing));
    when(assignmentRepo.findByComplaintId(complaintId))
        .thenReturn(
            Optional.of(
                new CrewAssignment(
                    assignmentId, complaintId, crewId, "op", AssignmentStatus.ASSIGNED, null, NOW, NOW)));

    assertThatThrownBy(() -> service.assignToCrew(complaintId, crewId, "op", "corr"))
        .isInstanceOf(ComplaintsDomainException.class)
        .extracting("httpStatus")
        .isEqualTo(409);

    when(assignmentRepo.findById(assignmentId))
        .thenReturn(
            Optional.of(
                new CrewAssignment(
                    assignmentId, complaintId, crewId, "op", AssignmentStatus.ASSIGNED, null, NOW, NOW)));
    assertThatThrownBy(() -> service.startAssignment(assignmentId, otherCrew, "c"))
        .isInstanceOf(ComplaintsDomainException.class)
        .extracting("httpStatus")
        .isEqualTo(404);

    when(complaintRepo.findByCitizen(any(), any(Integer.class), any(Integer.class)))
        .thenReturn(List.of());
    when(complaintRepo.findPage(any(), any(Integer.class), any(Integer.class)))
        .thenReturn(List.of());
    when(assignmentRepo.findByCrew(any(), any(Integer.class), any(Integer.class)))
        .thenReturn(List.of());

    assertThat(service.listCitizenComplaints(UUID.randomUUID(), -1, 0).size()).isEqualTo(20);
    assertThat(service.listOperatorComplaints(null, 0, 200).size()).isEqualTo(20);
    assertThat(service.listCrewAssignments(crewId, 0, 100).size()).isEqualTo(20);
  }
}
