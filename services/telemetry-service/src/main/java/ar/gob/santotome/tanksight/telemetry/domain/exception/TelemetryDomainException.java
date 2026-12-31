package ar.gob.santotome.tanksight.telemetry.domain.exception;

public class TelemetryDomainException extends RuntimeException {

  private final String code;
  private final int httpStatus;

  public TelemetryDomainException(String code, String message, int httpStatus) {
    super(message);
    this.code = code;
    this.httpStatus = httpStatus;
  }

  public String code() {
    return code;
  }

  public int httpStatus() {
    return httpStatus;
  }
}
