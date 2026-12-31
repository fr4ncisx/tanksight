package ar.gob.santotome.tanksight.identity.application.usecase;

import ar.gob.santotome.tanksight.identity.application.command.CreateInternalUserCommand;
import ar.gob.santotome.tanksight.identity.application.command.UpdateUserCommand;
import ar.gob.santotome.tanksight.identity.application.command.UpsertCustomerCommand;
import ar.gob.santotome.tanksight.identity.application.port.AdminIdentityUseCase;
import ar.gob.santotome.tanksight.identity.application.query.CrewMemberView;
import ar.gob.santotome.tanksight.identity.application.query.PagedView;
import ar.gob.santotome.tanksight.identity.application.query.UserSummaryView;
import ar.gob.santotome.tanksight.identity.domain.exception.IdentityDomainException;
import ar.gob.santotome.tanksight.identity.domain.model.CustomerProfile;
import ar.gob.santotome.tanksight.identity.domain.model.Role;
import ar.gob.santotome.tanksight.identity.domain.model.User;
import ar.gob.santotome.tanksight.identity.domain.model.UserId;
import ar.gob.santotome.tanksight.identity.domain.port.CustomerRegistryPort;
import ar.gob.santotome.tanksight.identity.domain.port.PasswordHasherPort;
import ar.gob.santotome.tanksight.identity.domain.port.UserRepositoryPort;
import ar.gob.santotome.tanksight.identity.domain.service.IdentityPolicy;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

public class AdminIdentityApplicationService implements AdminIdentityUseCase {

  private final UserRepositoryPort userRepository;
  private final CustomerRegistryPort customerRegistry;
  private final PasswordHasherPort passwordHasher;
  private final IdentityPolicy policy;
  private final Clock clock;
  private final int maxPageSize;

  public AdminIdentityApplicationService(
      UserRepositoryPort userRepository,
      CustomerRegistryPort customerRegistry,
      PasswordHasherPort passwordHasher,
      IdentityPolicy policy,
      Clock clock,
      int maxPageSize) {
    this.userRepository = userRepository;
    this.customerRegistry = customerRegistry;
    this.passwordHasher = passwordHasher;
    this.policy = policy;
    this.clock = clock;
    this.maxPageSize = maxPageSize;
  }

  @Override
  @Transactional(readOnly = true)
  public PagedView<UserSummaryView> listUsers(int page, int size) {
    int safePage = Math.max(0, page);
    int safeSize = Math.max(1, Math.min(size, maxPageSize));
    List<UserSummaryView> items =
        userRepository.findPage(safePage, safeSize).stream()
            .map(UserSummaryMapper::toView)
            .toList();
    return new PagedView<>(items, safePage, safeSize, userRepository.count());
  }

  @Override
  @Transactional(readOnly = true)
  public List<CrewMemberView> listActiveCrews() {
    return userRepository.findEnabledByRole(Role.CREW).stream()
        .map(u -> new CrewMemberView(u.id().value(), u.fullName()))
        .toList();
  }

  @Override
  @Transactional
  public UserSummaryView createInternalUser(CreateInternalUserCommand command) {
    String email = policy.normalizeEmail(command.email());
    policy.validatePassword(command.password());
    if (command.roles() == null
        || command.roles().isEmpty()
        || command.roles().contains(Role.CITIZEN)) {
      throw new IdentityDomainException(
          "INVALID_INTERNAL_ROLE", 400, "Internal user must have CREW, OPERATOR, or ADMIN role");
    }
    if (userRepository.findByEmail(email).isPresent()) {
      throw new IdentityDomainException(
          "USER_ALREADY_EXISTS", 409, "An account with this email already exists");
    }
    User user =
        new User(
            UserId.nextId(),
            email,
            null,
            null,
            command.fullName().trim(),
            passwordHasher.hash(command.password()),
            command.roles(),
            true,
            clock.instant());
    return UserSummaryMapper.toView(userRepository.save(user));
  }

  @Override
  @Transactional
  public UserSummaryView updateUser(UpdateUserCommand command) {
    User user =
        userRepository
            .findById(new UserId(command.userId()))
            .orElseThrow(
                () -> new IdentityDomainException("USER_NOT_FOUND", 404, "User not found"));
    user.updateProfile(command.fullName(), command.roles(), command.enabled());
    return UserSummaryMapper.toView(userRepository.save(user));
  }

  @Override
  @Transactional(readOnly = true)
  public PagedView<CustomerProfile> listCustomers(int page, int size) {
    int safePage = Math.max(0, page);
    int safeSize = Math.max(1, Math.min(size, maxPageSize));
    List<CustomerProfile> items = customerRegistry.findPage(safePage, safeSize);
    return new PagedView<>(items, safePage, safeSize, customerRegistry.count());
  }

  @Override
  @Transactional
  public CustomerProfile upsertCustomer(UpsertCustomerCommand command) {
    String customerNumber = policy.normalizeCustomerNumber(command.customerNumber());
    String dni = policy.normalizeDni(command.dni());
    CustomerProfile profile =
        new CustomerProfile(
            customerNumber,
            dni,
            command.fullName().trim(),
            command.address().trim(),
            command.zoneCode().trim().toUpperCase(),
            command.active());
    return customerRegistry.upsert(profile);
  }

  @Override
  @Transactional(readOnly = true)
  public CustomerProfile getCustomerProfileByUserId(UUID userId) {
    User user =
        userRepository
            .findById(new UserId(userId))
            .filter(u -> u.customerNumber() != null && !u.customerNumber().isBlank())
            .orElseThrow(
                () ->
                    new IdentityDomainException(
                        "CUSTOMER_PROFILE_NOT_FOUND", 404, "Customer profile not found"));
    return customerRegistry
        .findByCustomerNumber(user.customerNumber())
        .orElseThrow(
            () ->
                new IdentityDomainException(
                    "CUSTOMER_PROFILE_NOT_FOUND", 404, "Customer profile not found"));
  }
}
