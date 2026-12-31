package ar.gob.santotome.tanksight.identity.application.usecase;

import ar.gob.santotome.tanksight.identity.application.command.LoginCommand;
import ar.gob.santotome.tanksight.identity.application.port.SessionUseCase;
import ar.gob.santotome.tanksight.identity.application.query.AuthSessionView;
import ar.gob.santotome.tanksight.identity.application.query.UserSummaryView;
import ar.gob.santotome.tanksight.identity.domain.exception.IdentityDomainException;
import ar.gob.santotome.tanksight.identity.domain.model.CustomerProfile;
import ar.gob.santotome.tanksight.identity.domain.model.RefreshFamily;
import ar.gob.santotome.tanksight.identity.domain.model.TokenPair;
import ar.gob.santotome.tanksight.identity.domain.model.User;
import ar.gob.santotome.tanksight.identity.domain.model.UserId;
import ar.gob.santotome.tanksight.identity.domain.model.VerifiedRefreshClaims;
import ar.gob.santotome.tanksight.identity.domain.port.CustomerRegistryPort;
import ar.gob.santotome.tanksight.identity.domain.port.LoginAttemptStorePort;
import ar.gob.santotome.tanksight.identity.domain.port.PasswordHasherPort;
import ar.gob.santotome.tanksight.identity.domain.port.RefreshTokenStorePort;
import ar.gob.santotome.tanksight.identity.domain.port.TokenIssuerPort;
import ar.gob.santotome.tanksight.identity.domain.port.UserRepositoryPort;
import ar.gob.santotome.tanksight.identity.domain.service.IdentityPolicy;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

public class SessionApplicationService implements SessionUseCase {

  private final UserRepositoryPort userRepository;
  private final CustomerRegistryPort customerRegistry;
  private final PasswordHasherPort passwordHasher;
  private final TokenIssuerPort tokenIssuer;
  private final RefreshTokenStorePort refreshTokenStore;
  private final LoginAttemptStorePort loginAttemptStore;
  private final IdentityPolicy policy;

  public SessionApplicationService(
      UserRepositoryPort userRepository,
      CustomerRegistryPort customerRegistry,
      PasswordHasherPort passwordHasher,
      TokenIssuerPort tokenIssuer,
      RefreshTokenStorePort refreshTokenStore,
      LoginAttemptStorePort loginAttemptStore,
      IdentityPolicy policy) {
    this.userRepository = userRepository;
    this.customerRegistry = customerRegistry;
    this.passwordHasher = passwordHasher;
    this.tokenIssuer = tokenIssuer;
    this.refreshTokenStore = refreshTokenStore;
    this.loginAttemptStore = loginAttemptStore;
    this.policy = policy;
  }

  @Override
  @Transactional(readOnly = true)
  public AuthSessionView login(LoginCommand command) {
    if (command.identifier() == null
        || command.identifier().isBlank()
        || command.password() == null
        || command.password().isEmpty()) {
      throw new IdentityDomainException("INVALID_CREDENTIALS", 401, "Invalid credentials");
    }

    String rawIdentifier = command.identifier().trim();
    String lockoutKey = normalizeLockoutKey(rawIdentifier);
    if (loginAttemptStore.isLocked(lockoutKey)) {
      throw new IdentityDomainException(
          "LOGIN_TEMPORARILY_LOCKED",
          429,
          "Too many failed login attempts. Try again later.");
    }

    Optional<User> candidate =
        rawIdentifier.contains("@")
            ? userRepository.findByEmail(policy.normalizeEmail(rawIdentifier))
            : findByDniSafe(rawIdentifier);

    Optional<User> authenticated =
        candidate
            .filter(User::enabled)
            .filter(u -> passwordHasher.matches(command.password(), u.passwordHash()));
    if (authenticated.isEmpty()) {
      loginAttemptStore.recordFailure(lockoutKey);
      throw new IdentityDomainException("INVALID_CREDENTIALS", 401, "Invalid credentials");
    }
    loginAttemptStore.clearFailures(lockoutKey);
    User user = authenticated.get();

    String familyId = UUID.randomUUID().toString();
    TokenPair pair = tokenIssuer.issuePair(user, familyId);
    refreshTokenStore.saveFamily(
        new RefreshFamily(
            familyId, user.id().value(), pair.refreshJti(), true, pair.refreshExpiresAt()));
    return new AuthSessionView(toSummaryView(user), pair);
  }

  @Override
  @Transactional(readOnly = true)
  public AuthSessionView refresh(String rawRefreshToken) {
    if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
      throw new IdentityDomainException(
          "REFRESH_TOKEN_INVALID", 401, "Refresh token is missing or invalid");
    }

    VerifiedRefreshClaims claims =
        tokenIssuer
            .parseAndVerifyRefreshToken(rawRefreshToken)
            .orElseThrow(
                () ->
                    new IdentityDomainException(
                        "REFRESH_TOKEN_INVALID", 401, "Refresh token is missing or invalid"));

    RefreshFamily family =
        refreshTokenStore
            .findFamily(claims.familyId())
            .orElseThrow(
                () ->
                    new IdentityDomainException(
                        "REFRESH_TOKEN_INVALID", 401, "Refresh session not found"));

    if (!family.active() || !family.currentTokenId().equals(claims.tokenId())) {
      refreshTokenStore.revokeFamily(claims.familyId());
      throw new IdentityDomainException(
          "REFRESH_REUSE_DETECTED", 401, "Refresh token reuse detected; session family revoked");
    }

    User user =
        userRepository
            .findById(new UserId(claims.userId()))
            .filter(User::enabled)
            .orElseThrow(
                () -> {
                  refreshTokenStore.revokeFamily(claims.familyId());
                  return new IdentityDomainException(
                      "REFRESH_TOKEN_INVALID", 401, "Account is no longer active");
                });

    TokenPair rotated = tokenIssuer.issuePair(user, family.familyId());
    refreshTokenStore.saveFamily(
        new RefreshFamily(
            family.familyId(),
            user.id().value(),
            rotated.refreshJti(),
            true,
            rotated.refreshExpiresAt()));
    return new AuthSessionView(toSummaryView(user), rotated);
  }

  @Override
  public void logout(String accessJti, Instant accessExpiresAt, String rawRefreshToken) {
    if (accessJti != null && !accessJti.isBlank() && accessExpiresAt != null) {
      refreshTokenStore.addAccessToDenylist(accessJti, accessExpiresAt);
    }
    if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
      tokenIssuer
          .parseAndVerifyRefreshToken(rawRefreshToken)
          .ifPresent(claims -> refreshTokenStore.revokeFamily(claims.familyId()));
    }
  }

  @Override
  @Transactional(readOnly = true)
  public UserSummaryView getCurrentUser(UUID userId) {
    User user =
        userRepository
            .findById(new UserId(userId))
            .filter(User::enabled)
            .orElseThrow(
                () -> new IdentityDomainException("USER_NOT_FOUND", 404, "User not found"));
    return toSummaryView(user);
  }

  private UserSummaryView toSummaryView(User user) {
    if (user.customerNumber() == null || user.customerNumber().isBlank()) {
      return UserSummaryMapper.toView(user);
    }
    CustomerProfile profile = customerRegistry.findByCustomerNumber(user.customerNumber()).orElse(null);
    return UserSummaryMapper.toView(user, profile);
  }

  private Optional<User> findByDniSafe(String rawIdentifier) {
    String digits = rawIdentifier.replaceAll("[^0-9]", "");
    if (digits.length() < 7 || digits.length() > 8) {
      return Optional.empty();
    }
    return userRepository.findByDni(digits);
  }

  private static String normalizeLockoutKey(String rawIdentifier) {
    if (rawIdentifier.contains("@")) {
      return rawIdentifier.toLowerCase(Locale.ROOT);
    }
    String digits = rawIdentifier.replaceAll("[^0-9]", "");
    return (digits.length() >= 7 && digits.length() <= 8)
        ? digits
        : rawIdentifier.toLowerCase(Locale.ROOT);
  }
}
