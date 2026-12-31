package ar.gob.santotome.tanksight.complaints.domain.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ar.gob.santotome.tanksight.complaints.domain.exception.ComplaintsDomainException;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.AssignmentStatus;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ComplaintStatus;
import org.junit.jupiter.api.Test;

class ComplaintStateMachineTest {

  @Test
  void allowsValidComplaintAndAssignmentTransitions() {
    assertThatCode(
            () -> ComplaintStateMachine.requireComplaintTransition(ComplaintStatus.NEW, ComplaintStatus.IN_REVIEW))
        .doesNotThrowAnyException();
    assertThatCode(
            () -> ComplaintStateMachine.requireComplaintTransition(ComplaintStatus.NEW, ComplaintStatus.ASSIGNED))
        .doesNotThrowAnyException();
    assertThatCode(
            () -> ComplaintStateMachine.requireComplaintTransition(ComplaintStatus.IN_REVIEW, ComplaintStatus.ASSIGNED))
        .doesNotThrowAnyException();
    assertThatCode(
            () -> ComplaintStateMachine.requireComplaintTransition(ComplaintStatus.IN_REVIEW, ComplaintStatus.RESOLVED))
        .doesNotThrowAnyException();
    assertThatCode(
            () -> ComplaintStateMachine.requireComplaintTransition(ComplaintStatus.IN_REVIEW, ComplaintStatus.CLOSED))
        .doesNotThrowAnyException();
    assertThatCode(
            () -> ComplaintStateMachine.requireComplaintTransition(ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS))
        .doesNotThrowAnyException();
    assertThatCode(
            () -> ComplaintStateMachine.requireComplaintTransition(ComplaintStatus.ASSIGNED, ComplaintStatus.RESOLVED))
        .doesNotThrowAnyException();
    assertThatCode(
            () -> ComplaintStateMachine.requireComplaintTransition(ComplaintStatus.IN_PROGRESS, ComplaintStatus.RESOLVED))
        .doesNotThrowAnyException();
    assertThatCode(
            () -> ComplaintStateMachine.requireComplaintTransition(ComplaintStatus.RESOLVED, ComplaintStatus.CLOSED))
        .doesNotThrowAnyException();
    assertThatCode(
            () -> ComplaintStateMachine.requireAssignmentTransition(AssignmentStatus.ASSIGNED, AssignmentStatus.IN_PROGRESS))
        .doesNotThrowAnyException();
    assertThatCode(
            () -> ComplaintStateMachine.requireAssignmentTransition(AssignmentStatus.ASSIGNED, AssignmentStatus.RESOLVED))
        .doesNotThrowAnyException();
    assertThatCode(
            () -> ComplaintStateMachine.requireAssignmentTransition(AssignmentStatus.IN_PROGRESS, AssignmentStatus.RESOLVED))
        .doesNotThrowAnyException();
  }

  @Test
  void rejectsInvalidComplaintAndAssignmentTransitions() {
    assertThatThrownBy(
            () -> ComplaintStateMachine.requireComplaintTransition(ComplaintStatus.NEW, ComplaintStatus.CLOSED))
        .isInstanceOf(ComplaintsDomainException.class);
    assertThatThrownBy(
            () -> ComplaintStateMachine.requireComplaintTransition(ComplaintStatus.CLOSED, ComplaintStatus.NEW))
        .isInstanceOf(ComplaintsDomainException.class);
    assertThatThrownBy(
            () -> ComplaintStateMachine.requireComplaintTransition(ComplaintStatus.RESOLVED, ComplaintStatus.ASSIGNED))
        .isInstanceOf(ComplaintsDomainException.class);
    assertThatThrownBy(
            () -> ComplaintStateMachine.requireAssignmentTransition(AssignmentStatus.RESOLVED, AssignmentStatus.IN_PROGRESS))
        .isInstanceOf(ComplaintsDomainException.class);
    assertThatThrownBy(
            () -> ComplaintStateMachine.requireAssignmentTransition(AssignmentStatus.IN_PROGRESS, AssignmentStatus.ASSIGNED))
        .isInstanceOf(ComplaintsDomainException.class);
  }
}
