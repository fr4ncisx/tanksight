package ar.gob.santotome.tanksight.identity.application.usecase;

import ar.gob.santotome.tanksight.identity.application.command.RegisterCitizenCommand;
import ar.gob.santotome.tanksight.identity.application.command.VerifyIdentityCommand;
import ar.gob.santotome.tanksight.identity.application.port.RegisterCitizenUseCase;
import ar.gob.santotome.tanksight.identity.application.query.CustomerLookupView;
import ar.gob.santotome.tanksight.identity.application.query.UserSummaryView;
import ar.gob.santotome.tanksight.identity.application.query.VerificationResultView;
import ar.gob.santotome.tanksight.identity.domain.exception.IdentityDomainException;
import ar.gob.santotome.tanksight.identity.domain.model.CitizenRegistrationProfile;
import ar.gob.santotome.tanksight.identity.domain.model.CustomerProfile;
import ar.gob.santotome.tanksight.identity.domain.model.IdentityVerification;
import ar.gob.santotome.tanksight.identity.domain.model.RenaperPerson;
import ar.gob.santotome.tanksight.identity.domain.model.Role;
import ar.gob.santotome.tanksight.identity.domain.model.User;
import ar.gob.santotome.tanksight.identity.domain.model.UserId;
import ar.gob.santotome.tanksight.identity.domain.port.CustomerRegistryPort;
import ar.gob.santotome.tanksight.identity.domain.port.IdentityVerificationPort;
import ar.gob.santotome.tanksight.identity.domain.port.IdentityVerificationRepositoryPort;
import ar.gob.santotome.tanksight.identity.domain.port.PasswordHasherPort;
import ar.gob.santotome.tanksight.identity.domain.port.UserRepositoryPort;
import ar.gob.santotome.tanksight.identity.domain.service.IdentityPolicy;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

public class RegisterCitizenService implements RegisterCitizenUseCase {

  private final IdentityVerificationPort renaperPort;
  private final CustomerRegistryPort customerRegistryPort;
  private final IdentityVerificationRepositoryPort verificationRepository;
  private final UserRepositoryPort userRepository;
  private final PasswordHasherPort passwordHasher;
  private final IdentityPolicy policy;
  private final Clock clock;
  private final long verificationTokenTtlSeconds;

  public RegisterCitizenService(
      IdentityVerificationPort renaperPort,
      CustomerRegistryPort customerRegistryPort,
      IdentityVerificationRepositoryPort verificationRepository,
      UserRepositoryPort userRepository,
      PasswordHasherPort passwordHasher,
      IdentityPolicy policy,
      Clock clock,
      long verificationTokenTtlSeconds) {
    this.renaperPort = renaperPort;
    this.customerRegistryPort = customerRegistryPort;
    this.verificationRepository = verificationRepository;
    this.userRepository = userRepository;
    this.passwordHasher = passwordHasher;
    this.policy = policy;
    this.clock = clock;
    this.verificationTokenTtlSeconds = verificationTokenTtlSeconds;
  }

  @Override
  @Transactional(readOnly = true)
  public CustomerLookupView lookupCustomer(String rawCustomerNumber) {
    String customerNumber = policy.normalizeCustomerNumber(rawCustomerNumber);
    CustomerProfile profile =
        customerRegistryPort
            .findByCustomerNumber(customerNumber)
            .filter(CustomerProfile::active)
            .orElse(null);
    if (profile == null) {
      return new CustomerLookupView("NOT_FOUND", null, null, null, null, null, null);
    }
    if (userRepository.existsByCustomerNumber(customerNumber)) {
      return new CustomerLookupView("ALREADY_REGISTERED", null, null, null, null, null, null);
    }
    String[] nameParts = policy.splitFullName(profile.fullName());
    String[] addressParts = policy.splitStreetAddress(profile.address());
    return new CustomerLookupView(
        "AVAILABLE",
        policy.maskNamePart(nameParts[0]),
        policy.maskNamePart(nameParts[1]),
        policy.maskDni(profile.dni()),
        policy.maskStreetName(addressParts[0]),
        policy.maskStreetNumber(addressParts[1]),
        profile.zoneCode());
  }

  @Override
  @Transactional
  public VerificationResultView verifyIdentity(VerifyIdentityCommand command) {
    RenaperPerson person;
    CustomerProfile profile;
    if (command.provisional()) {
      String dni = policy.normalizeDni(command.dni());
      person =
          renaperPort
              .lookupByDni(dni)
              .filter(RenaperPerson::alive)
              .filter(p -> p.birthDate().equals(command.birthDate()))
              .filter(p -> policy.namesMatch(p.fullName(), command.fullName()))
              .orElseThrow(
                  () ->
                      new IdentityDomainException(
                          "IDENTITY_VERIFICATION_FAILED",
                          422,
                          "Identity data could not be verified"));
      profile = new CustomerProfile("PENDING", person.dni(), person.fullName(), "", "", true);
    } else {
      String customerNumber = policy.normalizeCustomerNumber(command.customerNumber());
      boolean lookupMode =
          command.dni() == null
              || command.dni().isBlank()
              || command.fullName() == null
              || command.fullName().isBlank();
      if (lookupMode) {
        profile =
            customerRegistryPort
                .findByCustomerNumber(customerNumber)
                .filter(CustomerProfile::active)
                .orElseThrow(
                    () ->
                        new IdentityDomainException(
                            "IDENTITY_VERIFICATION_FAILED",
                            422,
                            "Identity data could not be verified"));
        person =
            renaperPort
                .lookupByDni(profile.dni())
                .filter(RenaperPerson::alive)
                .filter(p -> p.birthDate().equals(command.birthDate()))
                .orElseThrow(
                    () ->
                        new IdentityDomainException(
                            "IDENTITY_VERIFICATION_FAILED",
                            422,
                            "Identity data could not be verified"));
      } else {
        String dni = policy.normalizeDni(command.dni());
        person =
            renaperPort
                .lookupByDni(dni)
                .filter(RenaperPerson::alive)
                .filter(p -> p.birthDate().equals(command.birthDate()))
                .filter(p -> policy.namesMatch(p.fullName(), command.fullName()))
                .orElseThrow(
                    () ->
                        new IdentityDomainException(
                            "IDENTITY_VERIFICATION_FAILED",
                            422,
                            "Identity data could not be verified"));

        profile =
            customerRegistryPort
                .findByCustomerNumber(customerNumber)
                .filter(CustomerProfile::active)
                .filter(c -> dni.equals(c.dni()))
                .orElseThrow(
                    () ->
                        new IdentityDomainException(
                            "CUSTOMER_MISMATCH",
                            422,
                            "Customer number does not match verified identity"));
      }
    }

    Instant now = clock.instant();
    Instant expiresAt = now.plusSeconds(verificationTokenTtlSeconds);
    String plainToken = policy.generateOpaqueToken();
    String tokenHash = policy.sha256Hex(plainToken);

    IdentityVerification verification =
        new IdentityVerification(
            UUID.randomUUID(),
            person.dni(),
            person.fullName(),
            person.birthDate(),
            profile.customerNumber(),
            profile.address(),
            profile.zoneCode(),
            tokenHash,
            expiresAt,
            null);
    verificationRepository.save(verification);
    return new VerificationResultView(plainToken, expiresAt);
  }

  @Override
  @Transactional
  public UserSummaryView register(RegisterCitizenCommand command) {
    String email = policy.normalizeEmail(command.email());
    policy.validatePassword(command.password());
    if (command.verificationToken() == null || command.verificationToken().isBlank()) {
      throw new IdentityDomainException(
          "VERIFICATION_TOKEN_INVALID", 422, "Verification token is invalid or expired");
    }
    if (!command.termsAccepted()) {
      throw new IdentityDomainException(
          "TERMS_NOT_ACCEPTED", 400, "Terms and privacy policy must be accepted");
    }
    if (!command.truthDeclared()) {
      throw new IdentityDomainException(
          "TRUTH_DECLARATION_REQUIRED", 400, "Truth declaration is required");
    }
    if (command.preferredContactChannel() == null
        || command.supplyRelationship() == null
        || command.connectionType() == null) {
      throw new IdentityDomainException(
          "INVALID_REQUEST", 400, "Contact channel, relationship, and connection type are required");
    }

    String phone = policy.normalizePhone(command.phone());
    String apartment = policy.normalizeOptionalText(command.apartment(), 40);
    String firstName = null;
    String lastName = null;
    String streetName = null;
    String streetNumber = null;
    String sectorCode = null;
    if (!command.useVerifiedProfile()) {
      firstName =
          policy.normalizeRequiredText(command.firstName(), "INVALID_REQUEST", "First name", 2, 80);
      lastName =
          policy.normalizeRequiredText(command.lastName(), "INVALID_REQUEST", "Last name", 2, 80);
      streetName =
          policy.normalizeRequiredText(
              command.streetName(), "INVALID_REQUEST", "Street name", 2, 120);
      streetNumber =
          policy.normalizeRequiredText(
              command.streetNumber(), "INVALID_REQUEST", "Street number", 1, 20);
      sectorCode =
          policy
              .normalizeRequiredText(command.sectorCode(), "INVALID_REQUEST", "Sector code", 2, 64)
              .toUpperCase(java.util.Locale.ROOT);
    }

    Instant now = clock.instant();
    String tokenHash = policy.sha256Hex(command.verificationToken().trim());
    IdentityVerification verification =
        verificationRepository
            .consumeByTokenHash(tokenHash, now)
            .orElseThrow(
                () ->
                    new IdentityDomainException(
                        "VERIFICATION_TOKEN_INVALID",
                        422,
                        "Verification token is invalid or expired"));

    if (userRepository.existsByEmailOrDni(email, verification.dni())) {
      throw new IdentityDomainException(
          "USER_ALREADY_EXISTS", 409, "An account with this email or DNI already exists");
    }

    boolean useVerifiedProfile =
        command.useVerifiedProfile() && !"PENDING".equals(verification.customerNumber());
    boolean isProvisional = "PENDING".equals(verification.customerNumber());
    String customerNumber = verification.customerNumber();
    String verificationStatus = isProvisional ? "PENDING" : "VERIFIED";

    if (useVerifiedProfile) {
      String[] nameParts = policy.splitFullName(verification.fullName());
      String[] addressParts = policy.splitStreetAddress(verification.address());
      firstName = nameParts[0];
      lastName = nameParts[1];
      streetName = addressParts[0];
      streetNumber = addressParts[1].isEmpty() ? "S/N" : addressParts[1];
      sectorCode = verification.zoneCode();
    } else if (isProvisional) {
      firstName =
          policy.normalizeRequiredText(command.firstName(), "INVALID_REQUEST", "First name", 2, 80);
      lastName =
          policy.normalizeRequiredText(command.lastName(), "INVALID_REQUEST", "Last name", 2, 80);
      streetName =
          policy.normalizeRequiredText(
              command.streetName(), "INVALID_REQUEST", "Street name", 2, 120);
      streetNumber =
          policy.normalizeRequiredText(
              command.streetNumber(), "INVALID_REQUEST", "Street number", 1, 20);
      sectorCode =
          policy
              .normalizeRequiredText(command.sectorCode(), "INVALID_REQUEST", "Sector code", 2, 64)
              .toUpperCase(java.util.Locale.ROOT);
      customerNumber = allocateProvisionalCustomerNumber();
      String fullAddress =
          apartment == null
              ? streetName + " " + streetNumber + ", Santo Tomé"
              : streetName + " " + streetNumber + ", " + apartment + ", Santo Tomé";
      customerRegistryPort.upsert(
          new CustomerProfile(
              customerNumber, verification.dni(), verification.fullName(), fullAddress, sectorCode, true));
    }

    String passwordHash = passwordHasher.hash(command.password());
    CitizenRegistrationProfile profile =
        new CitizenRegistrationProfile(
            firstName,
            lastName,
            verification.birthDate(),
            phone,
            command.preferredContactChannel(),
            streetName,
            streetNumber,
            apartment,
            sectorCode,
            command.supplyRelationship(),
            command.connectionType(),
            now,
            now,
            command.alertsOptIn());
    User citizen =
        new User(
            UserId.nextId(),
            email,
            verification.dni(),
            customerNumber,
            verification.fullName(),
            passwordHash,
            Set.of(Role.CITIZEN),
            true,
            now,
            profile,
            verificationStatus);
    User saved = userRepository.save(citizen);
    return UserSummaryMapper.toView(saved);
  }

  private String allocateProvisionalCustomerNumber() {
    String candidate;
    do {
      candidate = policy.generateProvisionalCustomerNumber();
    } while (customerRegistryPort.findByCustomerNumber(candidate).isPresent());
    return candidate;
  }
}
