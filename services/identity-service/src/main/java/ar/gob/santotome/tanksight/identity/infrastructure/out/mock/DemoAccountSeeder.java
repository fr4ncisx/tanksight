package ar.gob.santotome.tanksight.identity.infrastructure.out.mock;

import ar.gob.santotome.tanksight.identity.domain.model.CustomerProfile;
import ar.gob.santotome.tanksight.identity.domain.model.Role;
import ar.gob.santotome.tanksight.identity.domain.model.User;
import ar.gob.santotome.tanksight.identity.domain.model.UserId;
import ar.gob.santotome.tanksight.identity.domain.port.CustomerRegistryPort;
import ar.gob.santotome.tanksight.identity.domain.port.PasswordHasherPort;
import ar.gob.santotome.tanksight.identity.domain.port.UserRepositoryPort;
import java.time.Clock;
import java.util.EnumSet;
import java.util.Set;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
    prefix = "tanksight.identity.demo-seed",
    name = "enabled",
    havingValue = "true")
public class DemoAccountSeeder implements ApplicationRunner {

  private final IdentitySeedLoader seedLoader;
  private final CustomerRegistryPort customerRegistry;
  private final UserRepositoryPort userRepository;
  private final PasswordHasherPort passwordHasher;
  private final Environment environment;
  private final Clock clock;

  public DemoAccountSeeder(
      IdentitySeedLoader seedLoader,
      CustomerRegistryPort customerRegistry,
      UserRepositoryPort userRepository,
      PasswordHasherPort passwordHasher,
      Environment environment,
      Clock clock) {
    this.seedLoader = seedLoader;
    this.customerRegistry = customerRegistry;
    this.userRepository = userRepository;
    this.passwordHasher = passwordHasher;
    this.environment = environment;
    this.clock = clock;
  }

  @Override
  public void run(ApplicationArguments args) {
    IdentitySeedFile seed = seedLoader.load();
    for (IdentitySeedFile.CustomerSeedRecord customer : seed.customerRegistry()) {
      if (customerRegistry.findByCustomerNumber(customer.customerNumber()).isEmpty()) {
        customerRegistry.upsert(
            new CustomerProfile(
                customer.customerNumber(),
                customer.dni(),
                customer.fullName(),
                customer.address(),
                customer.zoneCode(),
                customer.active()));
      }
    }

    for (IdentitySeedFile.DemoAccountSeedRecord account : seed.demoAccounts()) {
      if (userRepository.findByEmail(account.email()).isPresent()) {
        continue;
      }
      String rawPassword = environment.getProperty(account.passwordEnvKey());
      if (rawPassword == null || rawPassword.isBlank()) {
        continue;
      }
      Set<Role> roles = EnumSet.noneOf(Role.class);
      for (String roleName : account.roles()) {
        roles.add(Role.valueOf(roleName));
      }
      userRepository.save(
          new User(
              UserId.nextId(),
              account.email(),
              account.dni(),
              account.customerNumber(),
              account.fullName(),
              passwordHasher.hash(rawPassword),
              roles,
              true,
              clock.instant()));
    }
  }
}
