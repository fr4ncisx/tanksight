package ar.gob.santotome.tanksight.realtime.infrastructure.in.messaging;

import ar.gob.santotome.tanksight.realtime.application.port.RealtimeHubUseCase;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.AlertSnapshot;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class RealtimeKafkaListeners {

  private static final Logger log = LoggerFactory.getLogger(RealtimeKafkaListeners.class);

  private final RealtimeHubUseCase hubUseCase;
  private final JsonMapper jsonMapper;

  public RealtimeKafkaListeners(RealtimeHubUseCase hubUseCase, JsonMapper jsonMapper) {
    this.hubUseCase = hubUseCase;
    this.jsonMapper = jsonMapper;
  }

  @KafkaListener(topics = "${tanksight.realtime.telemetry-sampled-topic}")
  public void onTelemetrySampled(String payload) {
    try {
      JsonNode d = jsonMapper.readTree(payload).path("data");
      if (d.path("tankId").isMissingNode()) {
        return;
      }
      hubUseCase.applyTelemetrySample(
          UUID.fromString(d.get("tankId").asText()),
          d.get("inflowM3h").asDouble(),
          d.get("outflowM3h").asDouble(),
          d.get("inflowLs").asDouble(),
          d.get("outflowLs").asDouble(),
          d.get("levelMeters").asDouble(),
          d.get("levelPct").asDouble(),
          d.get("volumeM3").asDouble(),
          d.hasNonNull("etaMinutes") ? d.get("etaMinutes").asDouble() : null,
          d.get("netFlowM3h").asDouble(),
          Instant.parse(d.get("sampledAt").asText()));
    } catch (RuntimeException ex) {
      log.warn("event=KAFKA_PAYLOAD_REJECTED topic=telemetry.sampled.v1");
    }
  }

  @KafkaListener(topics = "${tanksight.realtime.alert-changed-topic}")
  public void onAlertChanged(String payload) {
    try {
      JsonNode d = jsonMapper.readTree(payload).path("data");
      if (d.path("alertId").isMissingNode()) {
        return;
      }
      hubUseCase.applyAlertChanged(
          new AlertSnapshot(
              UUID.fromString(d.get("alertId").asText()),
              d.get("scopeType").asText(),
              UUID.fromString(d.get("scopeId").asText()),
              null,
              d.hasNonNull("zoneId") ? UUID.fromString(d.get("zoneId").asText()) : null,
              d.hasNonNull("zoneCode") ? d.get("zoneCode").asText() : null,
              d.hasNonNull("zoneName") ? d.get("zoneName").asText() : null,
              d.get("ruleType").asText(),
              d.get("severity").asText(),
              d.get("status").asText(),
              d.get("derivedZoneStatus").asText(),
              0.0,
              0.0,
              d.path("publicMessage").asText(""),
              d.path("publicMessage").asText(""),
              Instant.parse(d.get("openedAt").asText()),
              d.hasNonNull("resolvedAt") ? Instant.parse(d.get("resolvedAt").asText()) : null));
    } catch (RuntimeException ex) {
      log.warn("event=KAFKA_PAYLOAD_REJECTED topic=alert.changed.v1");
    }
  }

  @KafkaListener(topics = "${tanksight.realtime.network-changed-topic}")
  public void onNetworkChanged(String payload) {
    hubUseCase.refreshNetworkState();
  }

  @KafkaListener(topics = "${tanksight.realtime.complaint-changed-topic}")
  public void onComplaintChanged(String payload) {
    hubUseCase.refreshNetworkState();
  }
}
