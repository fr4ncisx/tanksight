package ar.gob.santotome.tanksight.identity.infrastructure.config;

import ar.gob.santotome.tanksight.identity.application.usecase.AdminIdentityApplicationService;
import ar.gob.santotome.tanksight.identity.application.usecase.RegisterCitizenService;
import ar.gob.santotome.tanksight.identity.application.usecase.SessionApplicationService;
import ar.gob.santotome.tanksight.identity.domain.model.ConnectionType;
import ar.gob.santotome.tanksight.identity.domain.model.ContactChannel;
import ar.gob.santotome.tanksight.identity.domain.model.SupplyRelationship;
import ar.gob.santotome.tanksight.identity.domain.port.CustomerRegistryPort;
import ar.gob.santotome.tanksight.identity.domain.port.IdentityVerificationPort;
import ar.gob.santotome.tanksight.identity.domain.port.IdentityVerificationRepositoryPort;
import ar.gob.santotome.tanksight.identity.domain.port.LoginAttemptStorePort;
import ar.gob.santotome.tanksight.identity.domain.port.PasswordHasherPort;
import ar.gob.santotome.tanksight.identity.domain.port.RefreshTokenStorePort;
import ar.gob.santotome.tanksight.identity.domain.port.TokenIssuerPort;
import ar.gob.santotome.tanksight.identity.domain.port.UserRepositoryPort;
import ar.gob.santotome.tanksight.identity.domain.service.IdentityPolicy;
import ar.gob.santotome.tanksight.identity.infrastructure.in.rest.IdentityDtos;
import ar.gob.santotome.tanksight.identity.infrastructure.out.mock.IdentitySeedFile;
import java.time.Clock;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.cloud.consul.model.http.agent.NewService;
import org.springframework.cloud.consul.model.http.agent.Service;
import org.springframework.cloud.consul.model.http.catalog.CatalogService;
import org.springframework.cloud.consul.model.http.catalog.Node;
import org.springframework.cloud.consul.model.http.health.Check;
import org.springframework.cloud.consul.model.http.health.HealthService;
import org.springframework.cloud.consul.model.http.kv.GetValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@RegisterReflectionForBinding({
  IdentityProperties.class,
  IdentityProperties.Toggle.class,
  IdentityProperties.Argon2Config.class,
  IdentityProperties.LockoutConfig.class,
  IdentityDtos.CustomerLookupRequest.class,
  IdentityDtos.CustomerLookupResponse.class,
  IdentityDtos.AccountRecoveryRequest.class,
  IdentityDtos.AccountRecoveryResponse.class,
  IdentityDtos.VerifyIdentityRequest.class,
  IdentityDtos.VerifyIdentityResponse.class,
  IdentityDtos.RegisterCitizenRequest.class,
  ContactChannel.class,
  SupplyRelationship.class,
  ConnectionType.class,
  IdentityDtos.LoginRequest.class,
  IdentityDtos.UserSummaryResponse.class,
  IdentityDtos.CreateInternalUserRequest.class,
  IdentityDtos.UpdateUserRequest.class,
  IdentityDtos.UpsertCustomerRequest.class,
  IdentityDtos.CustomerResponse.class,
  IdentityDtos.PagedResponse.class,
  IdentityDtos.CrewMemberResponse.class,
  IdentitySeedFile.class,
  IdentitySeedFile.RenaperSeedRecord.class,
  IdentitySeedFile.CustomerSeedRecord.class,
  IdentitySeedFile.DemoAccountSeedRecord.class,
  NewService.class,
  NewService.Check.class,
  Service.class,
  CatalogService.class,
  Node.class,
  Check.class,
  Check.CheckStatus.class,
  HealthService.class,
  HealthService.Node.class,
  HealthService.Service.class,
  GetValue.class
})
public class IdentityWiringConfig {

  @Bean
  public Clock systemClock() {
    return Clock.systemUTC();
  }

  @Bean
  public IdentityPolicy identityPolicy() {
    return new IdentityPolicy();
  }

  @Bean
  public RegisterCitizenService registerCitizenService(
      IdentityVerificationPort renaperPort,
      CustomerRegistryPort customerRegistryPort,
      IdentityVerificationRepositoryPort verificationRepository,
      UserRepositoryPort userRepository,
      PasswordHasherPort passwordHasher,
      IdentityPolicy policy,
      Clock clock,
      IdentityProperties properties) {
    return new RegisterCitizenService(
        renaperPort,
        customerRegistryPort,
        verificationRepository,
        userRepository,
        passwordHasher,
        policy,
        clock,
        properties.verificationTokenTtlSeconds());
  }

  @Bean
  public SessionApplicationService sessionApplicationService(
      UserRepositoryPort userRepository,
      CustomerRegistryPort customerRegistry,
      PasswordHasherPort passwordHasher,
      TokenIssuerPort tokenIssuer,
      RefreshTokenStorePort refreshTokenStore,
      LoginAttemptStorePort loginAttemptStore,
      IdentityPolicy policy) {
    return new SessionApplicationService(
        userRepository,
        customerRegistry,
        passwordHasher,
        tokenIssuer,
        refreshTokenStore,
        loginAttemptStore,
        policy);
  }

  @Bean
  public AdminIdentityApplicationService adminIdentityApplicationService(
      UserRepositoryPort userRepository,
      CustomerRegistryPort customerRegistry,
      PasswordHasherPort passwordHasher,
      IdentityPolicy policy,
      Clock clock,
      IdentityProperties properties) {
    return new AdminIdentityApplicationService(
        userRepository,
        customerRegistry,
        passwordHasher,
        policy,
        clock,
        properties.maxPageSize());
  }
}
