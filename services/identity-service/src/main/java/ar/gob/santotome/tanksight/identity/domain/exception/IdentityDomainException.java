package ar.gob.santotome.tanksight.identity.domain.exception;

public final class IdentityDomainException extends RuntimeException {

  private final String errorCode;
  private final int httpStatus;

  public IdentityDomainException(String errorCode, int httpStatus, String message) {
    super(message);
    this.errorCode = errorCode;
    this.httpStatus = httpStatus;
  }

  public String errorCode() {
    return errorCode;
  }

  public int httpStatus() {
    return httpStatus;
  }
}
