package ar.gob.santotome.tanksight.realtime.infrastructure.in.rest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class RealtimeExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(RealtimeExceptionHandler.class);

  @ExceptionHandler(ResponseStatusException.class)
  public ProblemDetail handleResponseStatus(ResponseStatusException ex) {
    HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
    HttpStatus resolved = status == null ? HttpStatus.INTERNAL_SERVER_ERROR : status;
    String detailMessage =
        resolved.is5xxServerError() ? "Internal server error" : ex.getReason();
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(resolved, detailMessage);
    detail.setTitle(resolved.name());
    detail.setProperty("code", resolved.name());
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
