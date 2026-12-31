package ar.gob.santotome.tanksight.simulator.infrastructure.in.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;

class SimulatorExceptionHandlerTest {

  private final SimulatorExceptionHandler handler = new SimulatorExceptionHandler();

  @Test
  void returnsSanitizedProblemDetailsForValidationBadRequestAndUnexpectedErrors() {
    ProblemDetail validation =
        handler.handleValidation(mock(MethodArgumentNotValidException.class));
    assertThat(validation.getStatus()).isEqualTo(400);
    assertThat(validation.getProperties()).containsEntry("code", "VALIDATION_ERROR");

    ProblemDetail badRequest = handler.handleBadRequest(new IllegalArgumentException("secret"));
    assertThat(badRequest.getStatus()).isEqualTo(400);
    assertThat(badRequest.getDetail()).isEqualTo("Invalid simulator request");

    ProblemDetail unexpected = handler.handleUnexpected(new RuntimeException("db password leak"));
    assertThat(unexpected.getStatus()).isEqualTo(500);
    assertThat(unexpected.getDetail()).isEqualTo("Internal server error");
  }
}
