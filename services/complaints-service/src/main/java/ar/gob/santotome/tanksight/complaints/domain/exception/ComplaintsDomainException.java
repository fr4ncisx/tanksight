package ar.gob.santotome.tanksight.complaints.domain.exception;

public class ComplaintsDomainException extends RuntimeException {

  private final String code;
  private final int httpStatus;

  public ComplaintsDomainException(String code, String message, int httpStatus) {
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
