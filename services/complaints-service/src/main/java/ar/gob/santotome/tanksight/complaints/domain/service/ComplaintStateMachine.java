package ar.gob.santotome.tanksight.complaints.domain.service;

import ar.gob.santotome.tanksight.complaints.domain.exception.ComplaintsDomainException;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.AssignmentStatus;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ComplaintStatus;

public final class ComplaintStateMachine {

  private ComplaintStateMachine() {}

  public static void requireComplaintTransition(ComplaintStatus from, ComplaintStatus to) {
    boolean allowed =
        switch (from) {
          case NEW -> to == ComplaintStatus.IN_REVIEW || to == ComplaintStatus.ASSIGNED;
          case IN_REVIEW -> to == ComplaintStatus.ASSIGNED || to == ComplaintStatus.RESOLVED || to == ComplaintStatus.CLOSED;
          case ASSIGNED -> to == ComplaintStatus.IN_PROGRESS || to == ComplaintStatus.RESOLVED;
          case IN_PROGRESS -> to == ComplaintStatus.RESOLVED;
          case RESOLVED -> to == ComplaintStatus.CLOSED;
          case CLOSED -> false;
        };
    if (!allowed) {
      throw new ComplaintsDomainException(
          "INVALID_COMPLAINT_TRANSITION",
          "Cannot transition complaint from " + from + " to " + to,
          409);
    }
  }

  public static void requireAssignmentTransition(AssignmentStatus from, AssignmentStatus to) {
    boolean allowed =
        switch (from) {
          case ASSIGNED -> to == AssignmentStatus.IN_PROGRESS || to == AssignmentStatus.RESOLVED;
          case IN_PROGRESS -> to == AssignmentStatus.RESOLVED;
          case RESOLVED -> false;
        };
    if (!allowed) {
      throw new ComplaintsDomainException(
          "INVALID_ASSIGNMENT_TRANSITION",
          "Cannot transition assignment from " + from + " to " + to,
          409);
    }
  }
}
