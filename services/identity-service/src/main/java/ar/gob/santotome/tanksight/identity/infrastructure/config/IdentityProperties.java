package ar.gob.santotome.tanksight.identity.infrastructure.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "tanksight.identity")
public record IdentityProperties(
    boolean cookieSecure,
    @NotBlank String cookieSameSite,
    @NotBlank String accessCookieName,
    @NotBlank String refreshCookieName,
    @NotBlank String csrfCookieName,
    @NotBlank String jwtIssuer,
    @NotBlank String jwtAudience,
    @Min(60) long jwtAccessTtlSeconds,
    @Min(300) long jwtRefreshTtlSeconds,
    @NotBlank String jwtKeyId,
    @NotBlank String jwtPrivateKeyPath,
    @NotBlank String jwtPublicKeyPath,
    @Min(60) long verificationTokenTtlSeconds,
    @Min(1) @Max(500) int maxPageSize,
    @NotBlank String seedPath,
    @NotBlank @Size(min = 32) String internalServiceToken,
    @NotNull @Valid Toggle mock,
    @NotNull @Valid Toggle demoSeed,
    @NotNull @Valid Argon2Config argon2,
    @NotNull @Valid LockoutConfig lockout) {

  public record Toggle(boolean enabled) {}

  public record Argon2Config(
      @Min(8) int saltLength,
      @Min(16) int hashLength,
      @Min(1) int parallelism,
      @Min(4096) int memoryKb,
      @Min(1) int iterations) {}

  public record LockoutConfig(@Min(3) int maxAttempts, @Min(30) long windowSeconds) {}
}
