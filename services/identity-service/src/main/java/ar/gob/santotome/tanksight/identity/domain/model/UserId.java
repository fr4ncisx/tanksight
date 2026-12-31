package ar.gob.santotome.tanksight.identity.domain.model;

import java.util.Objects;
import java.util.UUID;

public record UserId(UUID value) {
  public UserId {
    Objects.requireNonNull(value, "UserId is required");
  }

  public static UserId nextId() {
    return new UserId(UUID.randomUUID());
  }
}
