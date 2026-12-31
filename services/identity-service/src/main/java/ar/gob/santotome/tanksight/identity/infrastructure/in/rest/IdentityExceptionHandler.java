package ar.gob.santotome.tanksight.identity.infrastructure.in.rest;

import ar.gob.santotome.tanksight.identity.domain.exception.IdentityDomainException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class IdentityExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(IdentityExceptionHandler.class);
  private static final Set<String> AUTH_FAILURE_CODES =
      Set.of(
          "INVALID_CREDENTIALS",
          "REFRESH_REUSE_DETECTED",
          "REFRESH_TOKEN_INVALID",
          "IDENTITY_VERIFICATION_FAILED",
          "CUSTOMER_MISMATCH",
          "VERIFICATION_TOKEN_INVALID");

  @ExceptionHandler(IdentityDomainException.class)
  public ProblemDetail handleDomain(IdentityDomainException ex, HttpServletRequest request) {
    if (AUTH_FAILURE_CODES.contains(ex.errorCode())) {
      log.warn(
          "event=IDENTITY_AUTH_FAILURE code={} status={} correlationId={}",
          ex.errorCode(),
          ex.httpStatus(),
          correlationIdOf(request));
    }
    ProblemDetail detail =
        ProblemDetail.forStatusAndDetail(HttpStatus.valueOf(ex.httpStatus()), ex.getMessage());
    detail.setType(URI.create("https://tanksight.santotome.gob.ar/errors/" + ex.errorCode()));
    detail.setProperty("code", ex.errorCode());
    return detail;
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
    ProblemDetail detail =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Request validation failed");
    detail.setType(URI.create("https://tanksight.santotome.gob.ar/errors/VALIDATION_ERROR"));
    detail.setProperty("code", "VALIDATION_ERROR");
    return detail;
  }

  @ExceptionHandler(Exception.class)
  public ProblemDetail handleUnexpected(Exception ex) {
    log.error("event=UNHANDLED_EXCEPTION", ex);
    ProblemDetail detail =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error");
    detail.setType(URI.create("https://tanksight.santotome.gob.ar/errors/INTERNAL_ERROR"));
    detail.setProperty("code", "INTERNAL_ERROR");
    return detail;
  }

  private static String correlationIdOf(HttpServletRequest request) {
    if (request == null) {
      return "unknown";
    }
    String value = request.getHeader("X-Correlation-Id");
    return value == null || value.isBlank() ? "unknown" : value;
  }
}
