package ar.gob.santotome.tanksight.identity.infrastructure.in.rest;

import ar.gob.santotome.tanksight.identity.application.command.LoginCommand;
import ar.gob.santotome.tanksight.identity.application.command.RegisterCitizenCommand;
import ar.gob.santotome.tanksight.identity.application.command.VerifyIdentityCommand;
import ar.gob.santotome.tanksight.identity.application.port.RegisterCitizenUseCase;
import ar.gob.santotome.tanksight.identity.application.port.SessionUseCase;
import ar.gob.santotome.tanksight.identity.application.query.AuthSessionView;
import ar.gob.santotome.tanksight.identity.application.query.CustomerLookupView;
import ar.gob.santotome.tanksight.identity.application.query.UserSummaryView;
import ar.gob.santotome.tanksight.identity.application.query.VerificationResultView;
import ar.gob.santotome.tanksight.identity.domain.model.TokenPair;
import ar.gob.santotome.tanksight.identity.infrastructure.config.IdentityProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

  private static final Logger log = LoggerFactory.getLogger(AuthController.class);

  private final RegisterCitizenUseCase registerCitizenUseCase;
  private final SessionUseCase sessionUseCase;
  private final IdentityProperties properties;

  public AuthController(
      RegisterCitizenUseCase registerCitizenUseCase,
      SessionUseCase sessionUseCase,
      IdentityProperties properties) {
    this.registerCitizenUseCase = registerCitizenUseCase;
    this.sessionUseCase = sessionUseCase;
    this.properties = properties;
  }

  @PostMapping("/customers/lookup")
  public IdentityDtos.CustomerLookupResponse lookupCustomer(
      @Valid @RequestBody IdentityDtos.CustomerLookupRequest request,
      HttpServletRequest httpRequest) {
    CustomerLookupView result = registerCitizenUseCase.lookupCustomer(request.customerNumber());
    log.info(
        "event=CUSTOMER_LOOKUP status={} correlationId={}",
        result.status(),
        correlationIdOf(httpRequest));
    return new IdentityDtos.CustomerLookupResponse(
        result.status(),
        result.firstName(),
        result.lastName(),
        result.dni(),
        result.streetName(),
        result.streetNumber(),
        result.sectorCode());
  }

  @PostMapping("/recovery")
  @ResponseStatus(HttpStatus.ACCEPTED)
  public IdentityDtos.AccountRecoveryResponse requestRecovery(
      @Valid @RequestBody IdentityDtos.AccountRecoveryRequest request,
      HttpServletRequest httpRequest) {
    log.info("event=ACCOUNT_RECOVERY_REQUESTED correlationId={}", correlationIdOf(httpRequest));
    return new IdentityDtos.AccountRecoveryResponse("ACCEPTED");
  }

  @PostMapping("/identity/verify")
  public IdentityDtos.VerifyIdentityResponse verifyIdentity(
      @Valid @RequestBody IdentityDtos.VerifyIdentityRequest request,
      HttpServletRequest httpRequest) {
    VerificationResultView result =
        registerCitizenUseCase.verifyIdentity(
            new VerifyIdentityCommand(
                request.dni(),
                request.fullName(),
                request.birthDate(),
                request.customerNumber(),
                Boolean.TRUE.equals(request.provisional())));
    log.info("event=IDENTITY_VERIFY_OK correlationId={}", correlationIdOf(httpRequest));
    return new IdentityDtos.VerifyIdentityResponse(result.verificationToken(), result.expiresAt());
  }

  @PostMapping("/register")
  @ResponseStatus(HttpStatus.CREATED)
  public IdentityDtos.UserSummaryResponse register(
      @Valid @RequestBody IdentityDtos.RegisterCitizenRequest request,
      HttpServletRequest httpRequest) {
    UserSummaryView user =
        registerCitizenUseCase.register(
            new RegisterCitizenCommand(
                request.verificationToken(),
                request.email(),
                request.password(),
                request.firstName(),
                request.lastName(),
                request.phone(),
                request.preferredContactChannel(),
                request.streetName(),
                request.streetNumber(),
                request.apartment(),
                request.sectorCode(),
                request.supplyRelationship(),
                request.connectionType(),
                request.termsAccepted(),
                request.truthDeclared(),
                request.alertsOptIn(),
                Boolean.TRUE.equals(request.useVerifiedProfile())));
    log.info(
        "event=CITIZEN_REGISTER_OK userId={} correlationId={}",
        user.id(),
        correlationIdOf(httpRequest));
    return IdentityDtos.UserSummaryResponse.from(user);
  }

  @PostMapping("/login")
  public IdentityDtos.UserSummaryResponse login(
      @Valid @RequestBody IdentityDtos.LoginRequest request,
      HttpServletRequest httpRequest,
      HttpServletResponse response) {
    AuthSessionView session =
        sessionUseCase.login(new LoginCommand(request.identifier(), request.password()));
    writeSessionCookies(response, session.tokens());
    log.info(
        "event=LOGIN_OK userId={} roles={} correlationId={}",
        session.user().id(),
        session.user().roles(),
        correlationIdOf(httpRequest));
    return IdentityDtos.UserSummaryResponse.from(session.user());
  }

  @PostMapping("/refresh")
  public IdentityDtos.UserSummaryResponse refresh(
      HttpServletRequest request, HttpServletResponse response) {
    String rawRefresh = extractCookie(request, properties.refreshCookieName());
    try {
      AuthSessionView session = sessionUseCase.refresh(rawRefresh);
      writeSessionCookies(response, session.tokens());
      log.info(
          "event=REFRESH_OK userId={} correlationId={}",
          session.user().id(),
          correlationIdOf(request));
      return IdentityDtos.UserSummaryResponse.from(session.user());
    } catch (RuntimeException ex) {
      clearSessionCookies(response);
      throw ex;
    }
  }

  @PostMapping("/logout")
  public ResponseEntity<Void> logout(
      @AuthenticationPrincipal Jwt jwt, HttpServletRequest request, HttpServletResponse response) {
    String rawRefresh = extractCookie(request, properties.refreshCookieName());
    String jti = jwt == null ? null : jwt.getId();
    sessionUseCase.logout(jti, jwt == null ? null : jwt.getExpiresAt(), rawRefresh);
    clearSessionCookies(response);
    log.info(
        "event=LOGOUT_OK userId={} correlationId={}",
        jwt == null ? "unknown" : jwt.getSubject(),
        correlationIdOf(request));
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/me")
  public IdentityDtos.UserSummaryResponse me(@AuthenticationPrincipal Jwt jwt) {
    UserSummaryView user = sessionUseCase.getCurrentUser(UUID.fromString(jwt.getSubject()));
    return IdentityDtos.UserSummaryResponse.from(user);
  }

  private void writeSessionCookies(HttpServletResponse response, TokenPair tokens) {
    String csrfToken = UUID.randomUUID().toString();
    ResponseCookie accessCookie =
        ResponseCookie.from(properties.accessCookieName(), tokens.accessToken())
            .httpOnly(true)
            .secure(properties.cookieSecure())
            .sameSite(properties.cookieSameSite())
            .path("/api")
            .maxAge(Duration.ofSeconds(properties.jwtAccessTtlSeconds()))
            .build();

    ResponseCookie refreshCookie =
        ResponseCookie.from(properties.refreshCookieName(), tokens.refreshToken())
            .httpOnly(true)
            .secure(properties.cookieSecure())
            .sameSite(properties.cookieSameSite())
            .path("/api/v1/auth")
            .maxAge(Duration.ofSeconds(properties.jwtRefreshTtlSeconds()))
            .build();

    ResponseCookie csrfCookie =
        ResponseCookie.from(properties.csrfCookieName(), csrfToken)
            .httpOnly(false)
            .secure(properties.cookieSecure())
            .sameSite(properties.cookieSameSite())
            .path("/")
            .maxAge(Duration.ofSeconds(properties.jwtRefreshTtlSeconds()))
            .build();

    response.addHeader(HttpHeaders.SET_COOKIE, accessCookie.toString());
    response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.toString());
    response.addHeader(HttpHeaders.SET_COOKIE, csrfCookie.toString());
  }

  private void clearSessionCookies(HttpServletResponse response) {
    response.addHeader(
        HttpHeaders.SET_COOKIE,
        ResponseCookie.from(properties.accessCookieName(), "")
            .httpOnly(true)
            .secure(properties.cookieSecure())
            .sameSite(properties.cookieSameSite())
            .path("/api")
            .maxAge(Duration.ZERO)
            .build()
            .toString());
    response.addHeader(
        HttpHeaders.SET_COOKIE,
        ResponseCookie.from(properties.refreshCookieName(), "")
            .httpOnly(true)
            .secure(properties.cookieSecure())
            .sameSite(properties.cookieSameSite())
            .path("/api/v1/auth")
            .maxAge(Duration.ZERO)
            .build()
            .toString());
    response.addHeader(
        HttpHeaders.SET_COOKIE,
        ResponseCookie.from(properties.csrfCookieName(), "")
            .httpOnly(false)
            .secure(properties.cookieSecure())
            .sameSite(properties.cookieSameSite())
            .path("/")
            .maxAge(Duration.ZERO)
            .build()
            .toString());
  }

  private static String correlationIdOf(HttpServletRequest request) {
    String value = request == null ? null : request.getHeader("X-Correlation-Id");
    return value == null || value.isBlank() ? "unknown" : value;
  }

  private static String extractCookie(HttpServletRequest request, String name) {
    Cookie[] cookies = request.getCookies();
    if (cookies == null) {
      return null;
    }
    for (Cookie cookie : cookies) {
      if (name.equals(cookie.getName())) {
        return cookie.getValue();
      }
    }
    return null;
  }
}
