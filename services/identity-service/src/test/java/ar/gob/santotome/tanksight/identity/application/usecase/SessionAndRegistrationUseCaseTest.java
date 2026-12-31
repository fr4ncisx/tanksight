package ar.gob.santotome.tanksight.identity.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ar.gob.santotome.tanksight.identity.application.command.LoginCommand;
import ar.gob.santotome.tanksight.identity.application.command.RegisterCitizenCommand;
import ar.gob.santotome.tanksight.identity.application.command.VerifyIdentityCommand;
import ar.gob.santotome.tanksight.identity.application.query.AuthSessionView;
import ar.gob.santotome.tanksight.identity.application.query.VerificationResultView;
import ar.gob.santotome.tanksight.identity.domain.exception.IdentityDomainException;
import ar.gob.santotome.tanksight.identity.domain.model.ConnectionType;
import ar.gob.santotome.tanksight.identity.domain.model.ContactChannel;
import ar.gob.santotome.tanksight.identity.domain.model.CustomerProfile;
import ar.gob.santotome.tanksight.identity.domain.model.IdentityVerification;
import ar.gob.santotome.tanksight.identity.domain.model.RefreshFamily;
import ar.gob.santotome.tanksight.identity.domain.model.RenaperPerson;
import ar.gob.santotome.tanksight.identity.domain.model.SupplyRelationship;
import ar.gob.santotome.tanksight.identity.domain.model.TokenPair;
import ar.gob.santotome.tanksight.identity.domain.model.User;
import ar.gob.santotome.tanksight.identity.domain.model.UserId;
import ar.gob.santotome.tanksight.identity.domain.model.VerifiedRefreshClaims;
import ar.gob.santotome.tanksight.identity.domain.port.CustomerRegistryPort;
import ar.gob.santotome.tanksight.identity.domain.port.IdentityVerificationPort;
import ar.gob.santotome.tanksight.identity.domain.port.IdentityVerificationRepositoryPort;
import ar.gob.santotome.tanksight.identity.domain.port.LoginAttemptStorePort;
import ar.gob.santotome.tanksight.identity.domain.port.PasswordHasherPort;
import ar.gob.santotome.tanksight.identity.domain.port.RefreshTokenStorePort;
import ar.gob.santotome.tanksight.identity.domain.port.TokenIssuerPort;
import ar.gob.santotome.tanksight.identity.domain.port.UserRepositoryPort;
import ar.gob.santotome.tanksight.identity.domain.service.IdentityPolicy;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SessionAndRegistrationUseCaseTest {

  private final Instant now = Instant.parse("2026-12-25T15:00:00Z");
  private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);
  private final IdentityPolicy policy = new IdentityPolicy();
  private final Map<UserId, User> users = new HashMap<>();
  private final Map<String, IdentityVerification> verifications = new HashMap<>();
  private final Map<String, RefreshFamily> families = new HashMap<>();
  private final Set<String> denylist = new HashSet<>();
  private final Map<String, VerifiedRefreshClaims> refreshRegistry = new HashMap<>();
  private final Map<String, Integer> failedLogins = new HashMap<>();

  private final LoginAttemptStorePort loginAttempts =
      new LoginAttemptStorePort() {
        @Override
        public boolean isLocked(String identifierKey) {
          return failedLogins.getOrDefault(identifierKey, 0) >= 3;
        }

        @Override
        public void recordFailure(String identifierKey) {
          failedLogins.merge(identifierKey, 1, Integer::sum);
        }

        @Override
        public void clearFailures(String identifierKey) {
          failedLogins.remove(identifierKey);
        }
      };

  private final UserRepositoryPort userRepo =
      new UserRepositoryPort() {
        @Override
        public User save(User user) {
          users.put(user.id(), user);
          return user;
        }

        @Override
        public Optional<User> findById(UserId id) {
          return Optional.ofNullable(users.get(id));
        }

        @Override
        public Optional<User> findByEmail(String email) {
          return users.values().stream().filter(u -> email.equals(u.email())).findFirst();
        }

        @Override
        public Optional<User> findByDni(String dni) {
          return users.values().stream().filter(u -> dni.equals(u.dni())).findFirst();
        }

        @Override
        public boolean existsByEmailOrDni(String email, String dni) {
          return findByEmail(email).isPresent() || findByDni(dni).isPresent();
        }

        @Override
        public boolean existsByCustomerNumber(String customerNumber) {
          return users.values().stream()
              .anyMatch(u -> customerNumber.equalsIgnoreCase(u.customerNumber()));
        }

        @Override
        public List<User> findPage(int page, int size) {
          return users.values().stream().skip((long) page * size).limit(size).toList();
        }

        @Override
        public long count() {
          return users.size();
        }
      };

  private final IdentityVerificationRepositoryPort verificationRepo =
      new IdentityVerificationRepositoryPort() {
        @Override
        public void save(IdentityVerification verification) {
          verifications.put(verification.tokenHash(), verification);
        }

        @Override
        public Optional<IdentityVerification> consumeByTokenHash(String tokenHash, Instant at) {
          IdentityVerification current = verifications.get(tokenHash);
          if (current == null || current.consumedAt() != null || !current.expiresAt().isAfter(at)) {
            return Optional.empty();
          }
          IdentityVerification consumed =
              new IdentityVerification(
                  current.id(),
                  current.dni(),
                  current.fullName(),
                  current.birthDate(),
                  current.customerNumber(),
                  current.address(),
                  current.zoneCode(),
                  current.tokenHash(),
                  current.expiresAt(),
                  at);
          verifications.put(tokenHash, consumed);
          return Optional.of(consumed);
        }
      };

  private final PasswordHasherPort hasher =
      new PasswordHasherPort() {
        @Override
        public String hash(String rawPassword) {
          return "hash:" + rawPassword;
        }

        @Override
        public boolean matches(String rawPassword, String encodedHash) {
          return ("hash:" + rawPassword).equals(encodedHash);
        }
      };

  private final RefreshTokenStorePort refreshStore =
      new RefreshTokenStorePort() {
        @Override
        public void saveFamily(RefreshFamily family) {
          families.put(family.familyId(), family);
        }

        @Override
        public Optional<RefreshFamily> findFamily(String familyId) {
          return Optional.ofNullable(families.get(familyId));
        }

        @Override
        public void revokeFamily(String familyId) {
          RefreshFamily existing = families.get(familyId);
          if (existing != null) {
            families.put(
                familyId,
                new RefreshFamily(
                    existing.familyId(),
                    existing.userId(),
                    existing.currentTokenId(),
                    false,
                    existing.expiresAt()));
          }
        }

        @Override
        public void addAccessToDenylist(String accessJti, Instant expiresAt) {
          denylist.add(accessJti);
        }

        @Override
        public boolean isAccessRevoked(String accessJti) {
          return denylist.contains(accessJti);
        }
      };

  private final TokenIssuerPort tokenIssuer =
      new TokenIssuerPort() {
        @Override
        public TokenPair issuePair(User user, String familyId) {
          String accessJti = UUID.randomUUID().toString();
          String refreshJti = UUID.randomUUID().toString();
          String refreshToken = "rt-" + refreshJti;
          Instant accessExp = now.plusSeconds(900);
          Instant refreshExp = now.plusSeconds(3600);
          refreshRegistry.put(
              refreshToken,
              new VerifiedRefreshClaims(user.id().value(), familyId, refreshJti, refreshExp));
          return new TokenPair(
              "at-" + accessJti, accessJti, accessExp, refreshToken, refreshJti, familyId, refreshExp);
        }

        @Override
        public Optional<VerifiedRefreshClaims> parseAndVerifyRefreshToken(String rawRefreshToken) {
          return Optional.ofNullable(refreshRegistry.get(rawRefreshToken));
        }

        @Override
        public Map<String, Object> publicJwks() {
          return Map.of("keys", List.of());
        }
      };

  @Test
  void verifyRegisterLoginRotateAndDetectRefreshReuse() {
    IdentityVerificationPort renaper =
        dni ->
            "32444555".equals(dni)
                ? Optional.of(
                    new RenaperPerson("32444555", "Martin Gomez", LocalDate.of(1991, 9, 25), true))
                : Optional.empty();
    CustomerRegistryPort registry =
        new CustomerRegistryPort() {
          @Override
          public Optional<CustomerProfile> findByCustomerNumber(String customerNumber) {
            return "10000102".equals(customerNumber)
                ? Optional.of(
                    new CustomerProfile(
                        "10000102",
                        "32444555",
                        "Martin Gomez",
                        "Iriondo 2450",
                        "ZONE-GRAL-PAZ",
                        true))
                : Optional.empty();
          }

          @Override
          public List<CustomerProfile> findPage(int page, int size) {
            return List.of();
          }

          @Override
          public long count() {
            return 1;
          }

          @Override
          public CustomerProfile upsert(CustomerProfile profile) {
            return profile;
          }
        };

    RegisterCitizenService registration =
        new RegisterCitizenService(
            renaper, registry, verificationRepo, userRepo, hasher, policy, clock, 600);
    SessionApplicationService sessionService =
        new SessionApplicationService(
            userRepo, registry, hasher, tokenIssuer, refreshStore, loginAttempts, policy);

    var available = registration.lookupCustomer(" 10000102 ");
    assertThat(available.status()).isEqualTo("AVAILABLE");
    assertThat(available.firstName()).isEqualTo("M****");
    assertThat(available.lastName()).isEqualTo("G****");
    assertThat(available.dni()).isEqualTo("32***555");
    assertThat(available.streetName()).isEqualTo("Ir****");
    assertThat(available.streetNumber()).isEqualTo("24**");
    assertThat(available.sectorCode()).isEqualTo("ZONE-GRAL-PAZ");

    assertThat(registration.lookupCustomer("99999999").status()).isEqualTo("NOT_FOUND");

    VerificationResultView verified =
        registration.verifyIdentity(
            new VerifyIdentityCommand(null, null, LocalDate.of(1991, 9, 25), "10000102"));
    registration.register(
        new RegisterCitizenCommand(
            verified.verificationToken(),
            "martin@santotome.gob.ar",
            "StrongPass2026!",
            null,
            null,
            "+54 9 342 512 3456",
            ContactChannel.WHATSAPP,
            null,
            null,
            "2B",
            null,
            SupplyRelationship.OWNER,
            ConnectionType.RESIDENTIAL,
            true,
            true,
            true,
            true));

    var registeredLookup = registration.lookupCustomer("10000102");
    assertThat(registeredLookup.status()).isEqualTo("ALREADY_REGISTERED");
    assertThat(registeredLookup.dni()).isNull();
    assertThat(registeredLookup.firstName()).isNull();

    assertThatThrownBy(
            () ->
                registration.verifyIdentity(
                    new VerifyIdentityCommand(null, null, LocalDate.of(1990, 1, 1), "10000102")))
        .isInstanceOf(IdentityDomainException.class)
        .extracting("errorCode")
        .isEqualTo("IDENTITY_VERIFICATION_FAILED");

    assertThatThrownBy(
            () ->
                registration.register(
                    new RegisterCitizenCommand(
                        verified.verificationToken(),
                        "other@santotome.gob.ar",
                        "StrongPass2026!",
                        "Martín",
                        "Gómez",
                        "+54 9 342 512 3456",
                        ContactChannel.EMAIL,
                        "Iriondo",
                        "2450",
                        null,
                        "ZONE-GRAL-PAZ",
                        SupplyRelationship.OWNER,
                        ConnectionType.RESIDENTIAL,
                        true,
                        true,
                        false)))
        .isInstanceOf(IdentityDomainException.class)
        .extracting("errorCode")
        .isEqualTo("VERIFICATION_TOKEN_INVALID");

    AuthSessionView initial =
        sessionService.login(new LoginCommand("32444555", "StrongPass2026!"));
    assertThat(initial.user().zoneCode()).isNotBlank();
    assertThat(initial.user().address()).isNotBlank();
    AuthSessionView rotated = sessionService.refresh(initial.tokens().refreshToken());
    assertThat(rotated.tokens().refreshToken()).isNotEqualTo(initial.tokens().refreshToken());

    assertThatThrownBy(() -> sessionService.refresh(initial.tokens().refreshToken()))
        .isInstanceOf(IdentityDomainException.class)
        .extracting("errorCode")
        .isEqualTo("REFRESH_REUSE_DETECTED");

    assertThatThrownBy(() -> sessionService.refresh(rotated.tokens().refreshToken()))
        .isInstanceOf(IdentityDomainException.class)
        .extracting("errorCode")
        .isEqualTo("REFRESH_REUSE_DETECTED");

    AuthSessionView fresh = sessionService.login(new LoginCommand("martin@santotome.gob.ar", "StrongPass2026!"));
    sessionService.logout(
        fresh.tokens().accessJti(), fresh.tokens().accessExpiresAt(), fresh.tokens().refreshToken());
    assertThat(refreshStore.isAccessRevoked(fresh.tokens().accessJti())).isTrue();

    assertThat(initial.user().verificationStatus()).isEqualTo("VERIFIED");

    for (int i = 0; i < 3; i++) {
      assertThatThrownBy(
              () -> sessionService.login(new LoginCommand("martin@santotome.gob.ar", "WrongPass!")))
          .isInstanceOf(IdentityDomainException.class)
          .extracting("errorCode")
          .isEqualTo("INVALID_CREDENTIALS");
    }
    assertThatThrownBy(
            () ->
                sessionService.login(
                    new LoginCommand("martin@santotome.gob.ar", "StrongPass2026!")))
        .isInstanceOf(IdentityDomainException.class)
        .extracting("errorCode")
        .isEqualTo("LOGIN_TEMPORARILY_LOCKED");
    loginAttempts.clearFailures("martin@santotome.gob.ar");
    assertThat(
            sessionService
                .login(new LoginCommand("martin@santotome.gob.ar", "StrongPass2026!"))
                .user()
                .email())
        .isEqualTo("martin@santotome.gob.ar");
  }
}
