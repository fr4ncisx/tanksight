package ar.gob.santotome.tanksight.gateway.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "tanksight.gateway")
public record GatewayProperties(
    @NotBlank String accessCookieName,
    @NotBlank String csrfCookieName,
    @NotBlank String jwtPublicKeyPath,
    @NotBlank String jwtIssuer,
    @NotBlank String jwtAudience,
    @NotEmpty List<String> corsAllowedOrigins,
    @Min(1) long authRateLimitMaxRequests,
    @Min(1) long authRateLimitWindowSeconds,
    @Min(1) long authSessionRateLimitMaxRequests,
    @Min(1) long authSessionRateLimitWindowSeconds,
    @Min(1) long publicRateLimitMaxRequests,
    @Min(1) long publicRateLimitWindowSeconds,
    @Min(1) long citizenWriteRateLimitMaxRequests,
    @Min(1) long citizenWriteRateLimitWindowSeconds,
    @Min(1) long citizenReadRateLimitMaxRequests,
    @Min(1) long citizenReadRateLimitWindowSeconds,
    @Min(1) long operatorRateLimitMaxRequests,
    @Min(1) long operatorRateLimitWindowSeconds,
    @Min(1) long crewRateLimitMaxRequests,
    @Min(1) long crewRateLimitWindowSeconds,
    @Min(1) long adminRateLimitMaxRequests,
    @Min(1) long adminRateLimitWindowSeconds,
    @Min(1) int circuitBreakerFailureThreshold,
    @Min(1) long circuitBreakerOpenDurationSeconds,
    @Min(1) int circuitBreakerHalfOpenSuccessThreshold,
    @NotEmpty List<String> trustedProxyCidrs) {}
