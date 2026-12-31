package ar.gob.santotome.tanksight.simulator.infrastructure.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "tanksight.simulator")
public record SimulatorProperties(
    @NotBlank String accessCookieName,
    @NotBlank String csrfCookieName,
    @NotBlank String jwtIssuer,
    @NotBlank String jwtAudience,
    @NotBlank String jwtPublicKeyPath,
    @NotBlank String networkServiceBaseUrl,
    @NotBlank String telemetryServiceBaseUrl,
    @Min(500) @Max(60000) long tickMs,
    boolean schedulerEnabled,
    @Min(500) @Max(30000) int clientTimeoutMs,
    @NotBlank @Size(min = 32) String internalServiceToken) {}
