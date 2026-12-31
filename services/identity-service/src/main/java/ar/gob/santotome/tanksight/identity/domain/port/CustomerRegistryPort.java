package ar.gob.santotome.tanksight.identity.domain.port;

import ar.gob.santotome.tanksight.identity.domain.model.CustomerProfile;
import java.util.List;
import java.util.Optional;

public interface CustomerRegistryPort {

  Optional<CustomerProfile> findByCustomerNumber(String customerNumber);

  List<CustomerProfile> findPage(int page, int size);

  long count();

  CustomerProfile upsert(CustomerProfile profile);
}
