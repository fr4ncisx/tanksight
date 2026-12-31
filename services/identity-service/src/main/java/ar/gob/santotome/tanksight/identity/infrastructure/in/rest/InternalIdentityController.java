package ar.gob.santotome.tanksight.identity.infrastructure.in.rest;

import ar.gob.santotome.tanksight.identity.application.port.AdminIdentityUseCase;
import ar.gob.santotome.tanksight.identity.domain.port.TokenIssuerPort;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1")
public class InternalIdentityController {

  private final AdminIdentityUseCase adminIdentityUseCase;
  private final TokenIssuerPort tokenIssuerPort;

  public InternalIdentityController(
      AdminIdentityUseCase adminIdentityUseCase, TokenIssuerPort tokenIssuerPort) {
    this.adminIdentityUseCase = adminIdentityUseCase;
    this.tokenIssuerPort = tokenIssuerPort;
  }

  @GetMapping("/customers/by-user/{userId}")
  public IdentityDtos.CustomerResponse getCustomerProfileByUserId(
      @PathVariable("userId") UUID userId) {
    return IdentityDtos.CustomerResponse.from(
        adminIdentityUseCase.getCustomerProfileByUserId(userId));
  }

  @GetMapping("/jwks")
  public Map<String, Object> getJwks() {
    return tokenIssuerPort.publicJwks();
  }
}
