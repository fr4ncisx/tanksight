package ar.gob.santotome.tanksight.network.infrastructure.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "tanksight.network")
public record NetworkProperties(
    @NotBlank String accessCookieName,
    @NotBlank String csrfCookieName,
    @NotBlank String jwtIssuer,
    @NotBlank String jwtAudience,
    @NotBlank String jwtPublicKeyPath,
    @Min(1) @Max(200) int maxPageSize,
    @NotBlank String networkChangedTopic,
    boolean seedEnabled,
    @NotBlank String seedPath,
    @Min(250) long outboxPollMs,
    @Min(1) @Max(500) int outboxBatchSize,
    @NotBlank @Size(min = 32) String internalServiceToken) {}
