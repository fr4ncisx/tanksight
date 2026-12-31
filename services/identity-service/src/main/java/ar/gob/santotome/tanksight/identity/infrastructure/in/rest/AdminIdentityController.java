package ar.gob.santotome.tanksight.identity.infrastructure.in.rest;

import ar.gob.santotome.tanksight.identity.application.command.CreateInternalUserCommand;
import ar.gob.santotome.tanksight.identity.application.command.UpdateUserCommand;
import ar.gob.santotome.tanksight.identity.application.command.UpsertCustomerCommand;
import ar.gob.santotome.tanksight.identity.application.port.AdminIdentityUseCase;
import ar.gob.santotome.tanksight.identity.application.query.PagedView;
import ar.gob.santotome.tanksight.identity.application.query.UserSummaryView;
import ar.gob.santotome.tanksight.identity.domain.model.CustomerProfile;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminIdentityController {

  private static final Logger log = LoggerFactory.getLogger(AdminIdentityController.class);

  private final AdminIdentityUseCase adminIdentityUseCase;

  public AdminIdentityController(AdminIdentityUseCase adminIdentityUseCase) {
    this.adminIdentityUseCase = adminIdentityUseCase;
  }

  @GetMapping("/users")
  public IdentityDtos.PagedResponse<IdentityDtos.UserSummaryResponse> listUsers(
      @RequestParam(name = "page", defaultValue = "0") int page,
      @RequestParam(name = "size", defaultValue = "20") int size) {
    PagedView<UserSummaryView> result = adminIdentityUseCase.listUsers(page, size);
    return new IdentityDtos.PagedResponse<>(
        result.items().stream().map(IdentityDtos.UserSummaryResponse::from).toList(),
        result.page(),
        result.size(),
        result.totalElements());
  }

  @PostMapping("/users")
  @ResponseStatus(HttpStatus.CREATED)
  public IdentityDtos.UserSummaryResponse createInternalUser(
      @AuthenticationPrincipal Jwt jwt,
      @Valid @RequestBody IdentityDtos.CreateInternalUserRequest request,
      HttpServletRequest httpRequest) {
    UserSummaryView created =
        adminIdentityUseCase.createInternalUser(
            new CreateInternalUserCommand(
                request.email(), request.fullName(), request.password(), request.roles()));
    log.info(
        "event=ADMIN_USER_CREATED actorUserId={} targetUserId={} roles={} correlationId={}",
        jwt == null ? "unknown" : jwt.getSubject(),
        created.id(),
        created.roles(),
        correlationIdOf(httpRequest));
    return IdentityDtos.UserSummaryResponse.from(created);
  }

  @PatchMapping("/users/{userId}")
  public IdentityDtos.UserSummaryResponse updateUser(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("userId") UUID userId,
      @Valid @RequestBody IdentityDtos.UpdateUserRequest request,
      HttpServletRequest httpRequest) {
    UserSummaryView updated =
        adminIdentityUseCase.updateUser(
            new UpdateUserCommand(userId, request.fullName(), request.roles(), request.enabled()));
    log.info(
        "event=ADMIN_USER_UPDATED actorUserId={} targetUserId={} roles={} enabled={} correlationId={}",
        jwt == null ? "unknown" : jwt.getSubject(),
        updated.id(),
        updated.roles(),
        updated.enabled(),
        correlationIdOf(httpRequest));
    return IdentityDtos.UserSummaryResponse.from(updated);
  }

  @GetMapping("/customers")
  public IdentityDtos.PagedResponse<IdentityDtos.CustomerResponse> listCustomers(
      @RequestParam(name = "page", defaultValue = "0") int page,
      @RequestParam(name = "size", defaultValue = "20") int size) {
    PagedView<CustomerProfile> result = adminIdentityUseCase.listCustomers(page, size);
    return new IdentityDtos.PagedResponse<>(
        result.items().stream().map(IdentityDtos.CustomerResponse::from).toList(),
        result.page(),
        result.size(),
        result.totalElements());
  }

  @PostMapping("/customers")
  @ResponseStatus(HttpStatus.CREATED)
  public IdentityDtos.CustomerResponse upsertCustomer(
      @Valid @RequestBody IdentityDtos.UpsertCustomerRequest request) {
    CustomerProfile saved =
        adminIdentityUseCase.upsertCustomer(
            new UpsertCustomerCommand(
                request.customerNumber(),
                request.dni(),
                request.fullName(),
                request.address(),
                request.zoneCode(),
                request.active()));
    return IdentityDtos.CustomerResponse.from(saved);
  }

  private static String correlationIdOf(HttpServletRequest request) {
    String value = request == null ? null : request.getHeader("X-Correlation-Id");
    return value == null || value.isBlank() ? "unknown" : value;
  }
}
