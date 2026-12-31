package ar.gob.santotome.tanksight.identity.domain.port;

public interface LoginAttemptStorePort {

  boolean isLocked(String identifierKey);

  void recordFailure(String identifierKey);

  void clearFailures(String identifierKey);
}
