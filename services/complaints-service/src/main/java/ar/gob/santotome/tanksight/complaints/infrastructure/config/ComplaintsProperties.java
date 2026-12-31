package ar.gob.santotome.tanksight.complaints.infrastructure.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "tanksight.complaints")
public record ComplaintsProperties(
    @NotBlank String accessCookieName,
    @NotBlank String csrfCookieName,
    @NotBlank String jwtIssuer,
    @NotBlank String jwtAudience,
    @NotBlank String jwtPublicKeyPath,
    @Min(1) @Max(200) int maxPageSize,
    @NotBlank String identityServiceBaseUrl,
    @NotBlank String networkServiceBaseUrl,
    @NotBlank String complaintChangedTopic,
    boolean seedEnabled,
    @NotBlank String seedPath,
    @Min(250) long outboxPollMs,
    @Min(1) @Max(500) int outboxBatchSize,
    @Min(500) @Max(30000) int clientTimeoutMs,
    @NotBlank @Size(min = 32) String internalServiceToken) {}
