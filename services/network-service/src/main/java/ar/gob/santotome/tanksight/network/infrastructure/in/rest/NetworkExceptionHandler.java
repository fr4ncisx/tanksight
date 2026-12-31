package ar.gob.santotome.tanksight.network.infrastructure.in.rest;

import ar.gob.santotome.tanksight.network.domain.exception.NetworkDomainException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class NetworkExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(NetworkExceptionHandler.class);

  @ExceptionHandler(NetworkDomainException.class)
  public ProblemDetail handleDomainException(NetworkDomainException ex) {
    ProblemDetail detail =
        ProblemDetail.forStatusAndDetail(HttpStatus.valueOf(ex.httpStatus()), ex.getMessage());
    detail.setTitle(ex.code());
    detail.setProperty("code", ex.code());
    return detail;
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail handleValidationException(MethodArgumentNotValidException ex) {
    ProblemDetail detail =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Request validation failed");
    detail.setTitle("VALIDATION_ERROR");
    detail.setProperty("code", "VALIDATION_ERROR");
    return detail;
  }

  @ExceptionHandler(Exception.class)
  public ProblemDetail handleUnexpected(Exception ex) {
    log.error("event=UNHANDLED_EXCEPTION", ex);
    ProblemDetail detail =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error");
    detail.setTitle("INTERNAL_ERROR");
    detail.setProperty("code", "INTERNAL_ERROR");
    return detail;
  }
}
