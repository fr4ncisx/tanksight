package ar.gob.santotome.tanksight.identity.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ar.gob.santotome.tanksight.identity.application.command.CreateInternalUserCommand;
import ar.gob.santotome.tanksight.identity.application.command.LoginCommand;
import ar.gob.santotome.tanksight.identity.application.command.RegisterCitizenCommand;
import ar.gob.santotome.tanksight.identity.application.command.UpdateUserCommand;
import ar.gob.santotome.tanksight.identity.application.command.UpsertCustomerCommand;
import ar.gob.santotome.tanksight.identity.domain.exception.IdentityDomainException;
import ar.gob.santotome.tanksight.identity.domain.model.ConnectionType;
import ar.gob.santotome.tanksight.identity.domain.model.ContactChannel;
import ar.gob.santotome.tanksight.identity.domain.model.CustomerProfile;
import ar.gob.santotome.tanksight.identity.domain.model.Role;
import ar.gob.santotome.tanksight.identity.domain.model.SupplyRelationship;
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
import ar.gob.santotome.tanksight.identity.infrastructure.in.rest.IdentityExceptionHandler;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.yaml.snakeyaml.Yaml;

class IdentityPolicyAndAdminTest {

  private static final Instant NOW = Instant.parse("2026-12-25T12:00:00Z");
  private final IdentityPolicy policy = new IdentityPolicy();
  private final UserRepositoryPort userRepo = mock(UserRepositoryPort.class);
  private final CustomerRegistryPort customerRepo = mock(CustomerRegistryPort.class);
  private final PasswordHasherPort hasher = mock(PasswordHasherPort.class);
  private final TokenIssuerPort issuer = mock(TokenIssuerPort.class);
  private final RefreshTokenStorePort store = mock(RefreshTokenStorePort.class);
  private final LoginAttemptStorePort loginAttemptStore = mock(LoginAttemptStorePort.class);
  private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

  @Test
  void validatesIdentityPolicyBranches() {
    assertThat(policy.normalizeEmail("  User@Example.COM ")).isEqualTo("user@example.com");
    assertThat(policy.normalizeDni("30.111.222")).isEqualTo("30111222");
    assertThat(policy.normalizeCustomerNumber(" 10000101 ")).isEqualTo("10000101");
    assertThat(policy.namesMatch("Lucía Fernández", "lucia  fernandez")).isTrue();
    assertThat(policy.namesMatch("Lucia", null)).isFalse();
    assertThat(policy.generateOpaqueToken()).isNotBlank();
    assertThat(policy.sha256Hex("token")).hasSize(64);

    assertThatThrownBy(() -> policy.normalizeEmail("  "))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> policy.normalizeDni(null))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> policy.normalizeDni("123"))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> policy.normalizeCustomerNumber(" "))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> policy.validatePassword("short"))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> policy.validatePassword(null))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> policy.normalizeEmail(null))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> policy.normalizeDni("123456789"))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> policy.normalizeCustomerNumber(null))
        .isInstanceOf(IdentityDomainException.class);
  }

  @Test
  void coversAdminIdentityUseCaseBranchesAndCustomerLookup() {
    AdminIdentityApplicationService admin =
        new AdminIdentityApplicationService(userRepo, customerRepo, hasher, policy, clock, 20);
    when(hasher.hash(any())).thenReturn("hashed");
    when(userRepo.save(any())).thenAnswer(i -> i.getArgument(0));
    when(userRepo.findPage(0, 20)).thenReturn(List.of());
    when(userRepo.count()).thenReturn(0L);
    when(customerRepo.findPage(0, 20)).thenReturn(List.of());
    when(customerRepo.count()).thenReturn(0L);
    when(customerRepo.upsert(any())).thenAnswer(i -> i.getArgument(0));

    assertThat(admin.listUsers(-1, 50).size()).isEqualTo(20);
    assertThat(admin.listCustomers(-1, 50).size()).isEqualTo(20);

    assertThatThrownBy(
            () ->
                admin.createInternalUser(
                    new CreateInternalUserCommand("a@b.com", "A", "StrongPass2026!", Set.of(Role.CITIZEN))))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(
            () ->
                admin.createInternalUser(
                    new CreateInternalUserCommand("a@b.com", "A", "StrongPass2026!", Set.of())))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(
            () ->
                admin.createInternalUser(
                    new CreateInternalUserCommand("a@b.com", "A", "StrongPass2026!", null)))
        .isInstanceOf(IdentityDomainException.class);

    when(userRepo.findByEmail("op@b.com")).thenReturn(Optional.empty());
    var created =
        admin.createInternalUser(
            new CreateInternalUserCommand("op@b.com", "Op", "StrongPass2026!", Set.of(Role.OPERATOR)));
    assertThat(created.email()).isEqualTo("op@b.com");

    UUID id = UUID.randomUUID();
    when(userRepo.findByEmail("dup@b.com"))
        .thenReturn(
            Optional.of(
                new User(new UserId(id), "dup@b.com", null, null, "Dup", "h", Set.of(Role.ADMIN), true, NOW)));
    assertThatThrownBy(
            () ->
                admin.createInternalUser(
                    new CreateInternalUserCommand("dup@b.com", "D", "StrongPass2026!", Set.of(Role.ADMIN))))
        .isInstanceOf(IdentityDomainException.class);

    User citizen =
        new User(new UserId(id), "c@b.com", "30111222", "10000101", "C", "h", Set.of(Role.CITIZEN), true, NOW);
    when(userRepo.findById(new UserId(id))).thenReturn(Optional.of(citizen));
    assertThat(
            admin
                .updateUser(new UpdateUserCommand(id, "C New", Set.of(Role.CITIZEN), false))
                .enabled())
        .isFalse();

    when(customerRepo.findByCustomerNumber("10000101"))
        .thenReturn(Optional.of(new CustomerProfile("10000101", "30111222", "C", "Addr", "Z1", true)));
    assertThat(admin.getCustomerProfileByUserId(id).zoneCode()).isEqualTo("Z1");
    assertThat(
            admin
                .upsertCustomer(new UpsertCustomerCommand("10000102", "32444555", "M", "Addr 2", "z2", true))
                .customerNumber())
        .isEqualTo("10000102");

    UUID missingId = UUID.randomUUID();
    when(userRepo.findById(new UserId(missingId))).thenReturn(Optional.empty());
    assertThatThrownBy(() -> admin.updateUser(new UpdateUserCommand(missingId, "X", Set.of(Role.ADMIN), true)))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> admin.getCustomerProfileByUserId(missingId))
        .isInstanceOf(IdentityDomainException.class);
  }

  @Test
  @SuppressWarnings("unchecked")
  void coversSessionErrorsLogoutExceptionHandlerAndOpenApiContract() throws IOException {
    SessionApplicationService sessions =
        new SessionApplicationService(
            userRepo, customerRepo, hasher, issuer, store, loginAttemptStore, policy);

    assertThatThrownBy(() -> sessions.login(new LoginCommand(null, "pw")))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> sessions.login(new LoginCommand(" ", "pw")))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> sessions.login(new LoginCommand("u@b.com", null)))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> sessions.login(new LoginCommand("u@b.com", "")))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> sessions.login(new LoginCommand("123", "pw")))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> sessions.login(new LoginCommand("123456789", "pw")))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> sessions.refresh(null))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(() -> sessions.refresh(" "))
        .isInstanceOf(IdentityDomainException.class);
    when(issuer.parseAndVerifyRefreshToken("bad")).thenReturn(Optional.empty());
    assertThatThrownBy(() -> sessions.refresh("bad"))
        .isInstanceOf(IdentityDomainException.class);

    UUID uid = UUID.randomUUID();
    when(issuer.parseAndVerifyRefreshToken("good"))
        .thenReturn(Optional.of(new VerifiedRefreshClaims(uid, "fam-1", "tok-1", NOW.plusSeconds(60))));
    when(store.findFamily("fam-1")).thenReturn(Optional.empty());
    assertThatThrownBy(() -> sessions.refresh("good"))
        .isInstanceOf(IdentityDomainException.class);

    when(store.findFamily("fam-1"))
        .thenReturn(
            Optional.of(
                new ar.gob.santotome.tanksight.identity.domain.model.RefreshFamily(
                    "fam-1", uid, "tok-1", true, NOW.plusSeconds(60))));
    when(userRepo.findById(new UserId(uid)))
        .thenReturn(
            Optional.of(
                new User(new UserId(uid), "x@b.com", null, null, "X", "h", Set.of(Role.ADMIN), false, NOW)));
    assertThatThrownBy(() -> sessions.refresh("good"))
        .isInstanceOf(IdentityDomainException.class);

    sessions.logout(null, null, null);
    sessions.logout(" ", NOW, " ");
    sessions.logout("jti-1", null, "bad");
    sessions.logout("jti-1", NOW.plusSeconds(60), "good");
    verify(store).addAccessToDenylist("jti-1", NOW.plusSeconds(60));
    verify(store, org.mockito.Mockito.atLeastOnce()).revokeFamily("fam-1");

    when(userRepo.findById(new UserId(uid))).thenReturn(Optional.empty());
    assertThatThrownBy(() -> sessions.getCurrentUser(uid))
        .isInstanceOf(IdentityDomainException.class);

    RegisterCitizenService reg =
        new RegisterCitizenService(null, null, null, userRepo, hasher, policy, clock, 600);
    assertThatThrownBy(
            () ->
                reg.register(
                    new RegisterCitizenCommand(
                        " ",
                        "a@b.com",
                        "StrongPass2026!",
                        "Ana",
                        "Pérez",
                        "3425001122",
                        ContactChannel.EMAIL,
                        "Av. 7 de Marzo",
                        "1840",
                        null,
                        "ZONE-CENTRO",
                        SupplyRelationship.OWNER,
                        ConnectionType.RESIDENTIAL,
                        true,
                        true,
                        false)))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(
            () ->
                reg.register(
                    new RegisterCitizenCommand(
                        null,
                        "a@b.com",
                        "StrongPass2026!",
                        "Ana",
                        "Pérez",
                        "3425001122",
                        ContactChannel.EMAIL,
                        "Av. 7 de Marzo",
                        "1840",
                        null,
                        "ZONE-CENTRO",
                        SupplyRelationship.OWNER,
                        ConnectionType.RESIDENTIAL,
                        true,
                        true,
                        false)))
        .isInstanceOf(IdentityDomainException.class);
    assertThatThrownBy(
            () ->
                reg.register(
                    new RegisterCitizenCommand(
                        "valid-token-value",
                        "a@b.com",
                        "StrongPass2026!",
                        "Ana",
                        "Pérez",
                        "3425001122",
                        ContactChannel.EMAIL,
                        "Av. 7 de Marzo",
                        "1840",
                        null,
                        "ZONE-CENTRO",
                        SupplyRelationship.OWNER,
                        ConnectionType.RESIDENTIAL,
                        false,
                        true,
                        false)))
        .isInstanceOf(IdentityDomainException.class)
        .extracting("errorCode")
        .isEqualTo("TERMS_NOT_ACCEPTED");
    assertThatThrownBy(
            () ->
                reg.register(
                    new RegisterCitizenCommand(
                        "valid-token-value",
                        "a@b.com",
                        "StrongPass2026!",
                        "Ana",
                        "Pérez",
                        "3425001122",
                        ContactChannel.EMAIL,
                        "Av. 7 de Marzo",
                        "1840",
                        null,
                        "ZONE-CENTRO",
                        SupplyRelationship.OWNER,
                        ConnectionType.RESIDENTIAL,
                        true,
                        false,
                        false)))
        .isInstanceOf(IdentityDomainException.class)
        .extracting("errorCode")
        .isEqualTo("TRUTH_DECLARATION_REQUIRED");

    assertThatThrownBy(
            () ->
                reg.register(
                    new RegisterCitizenCommand(
                        "valid-token-value",
                        "a@b.com",
                        "StrongPass2026!",
                        "Ana",
                        "Pérez",
                        "3425001122",
                        null,
                        "Av. 7 de Marzo",
                        "1840",
                        null,
                        "ZONE-CENTRO",
                        SupplyRelationship.OWNER,
                        ConnectionType.RESIDENTIAL,
                        true,
                        true,
                        false)))
        .isInstanceOf(IdentityDomainException.class)
        .extracting("errorCode")
        .isEqualTo("INVALID_REQUEST");

    IdentityExceptionHandler handler = new IdentityExceptionHandler();
    ProblemDetail d =
        handler.handleDomain(new IdentityDomainException("ERR", 409, "conflict"), null);
    assertThat(d.getStatus()).isEqualTo(409);
    org.springframework.mock.web.MockHttpServletRequest authReq =
        new org.springframework.mock.web.MockHttpServletRequest();
    authReq.addHeader("X-Correlation-Id", "corr-id-1");
    assertThat(
            handler
                .handleDomain(
                    new IdentityDomainException("INVALID_CREDENTIALS", 401, "bad"), authReq)
                .getStatus())
        .isEqualTo(401);
    assertThat(handler.handleValidation(mock(MethodArgumentNotValidException.class)).getStatus())
        .isEqualTo(400);
    assertThat(handler.handleUnexpected(new RuntimeException("boom")).getStatus()).isEqualTo(500);

    Map<String, Object> spec =
        new Yaml()
            .load(Files.readString(Path.of("../../contracts/openapi/identity-service.v1.yaml")));
    Map<String, Object> paths = (Map<String, Object>) spec.get("paths");
    assertThat(paths)
        .containsKeys(
            "/api/v1/auth/login",
            "/api/v1/auth/refresh",
            "/api/v1/auth/logout",
            "/api/v1/admin/users");
  }
}
