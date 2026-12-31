package ar.gob.santotome.tanksight.realtime.infrastructure.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "tanksight.realtime")
public record RealtimeProperties(
    @NotBlank String accessCookieName,
    @NotBlank String jwtIssuer,
    @NotBlank String jwtAudience,
    @NotBlank String jwtPublicKeyPath,
    @NotBlank String networkServiceBaseUrl,
    @NotBlank String telemetryServiceBaseUrl,
    @NotBlank String alertingServiceBaseUrl,
    @NotBlank String telemetrySampledTopic,
    @NotBlank String networkChangedTopic,
    @NotBlank String alertChangedTopic,
    @NotBlank String complaintChangedTopic,
    @Min(1000) long heartbeatIntervalMs,
    @Min(500) long clientTimeoutMs,
    @Min(10) long snapshotTtlSeconds,
    @Min(1) int maxSseConnectionsPerIp,
    @Min(1) int maxSseConnectionsTotal,
    @NotEmpty List<String> trustedProxyCidrs,
    @NotBlank @Size(min = 32) String internalServiceToken) {}
