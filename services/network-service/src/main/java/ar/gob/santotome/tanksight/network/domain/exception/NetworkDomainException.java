package ar.gob.santotome.tanksight.network.domain.exception;

public class NetworkDomainException extends RuntimeException {

  private final String code;
  private final int httpStatus;

  public NetworkDomainException(String code, String message, int httpStatus) {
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
