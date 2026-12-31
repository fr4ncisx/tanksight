package ar.gob.santotome.tanksight.alerting.domain.exception;

public class AlertingDomainException extends RuntimeException {

  private final String code;
  private final int httpStatus;

  public AlertingDomainException(String code, String message, int httpStatus) {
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
