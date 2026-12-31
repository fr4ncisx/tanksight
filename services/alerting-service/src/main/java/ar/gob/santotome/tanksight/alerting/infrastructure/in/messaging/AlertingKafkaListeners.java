package ar.gob.santotome.tanksight.alerting.infrastructure.in.messaging;

import ar.gob.santotome.tanksight.alerting.application.port.AlertingUseCase;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.ComplaintEvent;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.TelemetrySampleEvent;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.NetworkMetadataPort;
import java.time.Instant;
import java.util.UUID;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class AlertingKafkaListeners {

  private final AlertingUseCase alertingUseCase;
  private final NetworkMetadataPort networkMetadata;
  private final JsonMapper jsonMapper;

  public AlertingKafkaListeners(
      AlertingUseCase alertingUseCase,
      NetworkMetadataPort networkMetadata,
      JsonMapper jsonMapper) {
    this.alertingUseCase = alertingUseCase;
    this.networkMetadata = networkMetadata;
    this.jsonMapper = jsonMapper;
  }

  @KafkaListener(topics = "${tanksight.alerting.telemetry-sampled-topic}")
  public void onTelemetrySampled(String payload) {
    JsonNode envelope = jsonMapper.readTree(payload);
    JsonNode data = envelope.path("data");
    if (envelope.path("id").isMissingNode() || data.path("tankId").isMissingNode()) {
      throw new IllegalArgumentException("Malformed telemetry.sampled.v1 envelope");
    }
    TelemetrySampleEvent event =
        new TelemetrySampleEvent(
            UUID.fromString(envelope.get("id").asText()),
            UUID.fromString(data.get("tankId").asText()),
            data.get("tankCode").asText(),
            Instant.parse(data.get("sampledAt").asText()),
            data.get("inflowM3h").asDouble(),
            data.get("outflowM3h").asDouble(),
            data.get("levelPct").asDouble(),
            data.hasNonNull("etaMinutes") ? data.get("etaMinutes").asDouble() : null,
            envelope.path("correlationId").asText(""));
    alertingUseCase.evaluateTelemetry(event);
  }

  @KafkaListener(topics = "${tanksight.alerting.network-changed-topic}")
  public void onNetworkChanged(String payload) {
    networkMetadata.invalidateCache();
  }

  @KafkaListener(topics = "${tanksight.alerting.complaint-changed-topic}")
  public void onComplaintChanged(String payload) {
    JsonNode envelope = jsonMapper.readTree(payload);
    JsonNode data = envelope.path("data");
    if (envelope.path("id").isMissingNode() || data.path("zoneId").isMissingNode()) {
      throw new IllegalArgumentException("Malformed complaint.changed.v1 envelope");
    }
    if (!"CREATED".equalsIgnoreCase(data.path("action").asText("CREATED"))) {
      return;
    }
    ComplaintEvent event =
        new ComplaintEvent(
            UUID.fromString(envelope.get("id").asText()),
            UUID.fromString(data.get("zoneId").asText()),
            Instant.parse(envelope.get("occurredAt").asText()),
            envelope.path("correlationId").asText(""));
    alertingUseCase.evaluateComplaint(event);
  }
}
