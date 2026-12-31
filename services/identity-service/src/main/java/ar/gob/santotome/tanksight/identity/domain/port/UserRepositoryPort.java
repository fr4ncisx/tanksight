package ar.gob.santotome.tanksight.identity.domain.port;

import ar.gob.santotome.tanksight.identity.domain.model.Role;
import ar.gob.santotome.tanksight.identity.domain.model.User;
import ar.gob.santotome.tanksight.identity.domain.model.UserId;
import java.util.List;
import java.util.Optional;

public interface UserRepositoryPort {

  User save(User user);

  Optional<User> findById(UserId id);

  Optional<User> findByEmail(String email);

  Optional<User> findByDni(String dni);

  boolean existsByEmailOrDni(String email, String dni);

  boolean existsByCustomerNumber(String customerNumber);

  List<User> findPage(int page, int size);

  long count();

  default List<User> findEnabledByRole(Role role) {
    return List.of();
  }
}
