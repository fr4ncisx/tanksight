package ar.gob.santotome.tanksight.realtime.infrastructure.out.client;

import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.AlertSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.ScheduledCutSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.TankSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.ZoneSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.ServiceStatus;
import ar.gob.santotome.tanksight.realtime.domain.port.RealtimePorts.BootstrapClientPort;
import ar.gob.santotome.tanksight.realtime.infrastructure.config.RealtimeProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class WebClientBootstrapAdapter implements BootstrapClientPort {

  private final WebClient networkClient;
  private final WebClient telemetryClient;
  private final WebClient alertingClient;
  private final JsonMapper jsonMapper;
  private final Duration timeout;

  public WebClientBootstrapAdapter(
      WebClient.Builder loadBalancedWebClientBuilder,
      RealtimeProperties properties,
      JsonMapper jsonMapper) {
    this.networkClient =
        loadBalancedWebClientBuilder.baseUrl(properties.networkServiceBaseUrl()).build();
    this.telemetryClient =
        loadBalancedWebClientBuilder.baseUrl(properties.telemetryServiceBaseUrl()).build();
    this.alertingClient =
        loadBalancedWebClientBuilder.baseUrl(properties.alertingServiceBaseUrl()).build();
    this.jsonMapper = jsonMapper;
    this.timeout = Duration.ofMillis(properties.clientTimeoutMs());
  }

  @Override
  public Mono<List<TankSnapshot>> fetchTanks() {
    return networkClient
        .get()
        .uri("/internal/v1/tanks")
        .retrieve()
        .bodyToMono(String.class)
        .timeout(timeout)
        .map(this::parseTanks);
  }

  @Override
  public Mono<List<ZoneSnapshot>> fetchZones() {
    return networkClient
        .get()
        .uri("/internal/v1/zones")
        .retrieve()
        .bodyToMono(String.class)
        .timeout(timeout)
        .map(this::parseZones);
  }

  @Override
  public Mono<List<AlertSnapshot>> fetchActiveAlerts() {
    return alertingClient
        .get()
        .uri("/internal/v1/alerts/active")
        .retrieve()
        .bodyToMono(String.class)
        .timeout(timeout)
        .map(this::parseAlerts);
  }

  @Override
  public Mono<List<ScheduledCutSnapshot>> fetchActiveCuts() {
    return networkClient
        .get()
        .uri("/internal/v1/scheduled-cuts/active")
        .retrieve()
        .bodyToMono(String.class)
        .timeout(timeout)
        .map(this::parseCuts);
  }

  @Override
  public Mono<List<TankSnapshot>> fetchLatestTelemetry() {
    return telemetryClient
        .get()
        .uri("/internal/v1/telemetry/latest")
        .retrieve()
        .bodyToMono(String.class)
        .timeout(timeout)
        .map(this::parseTelemetryLatest);
  }

  private List<TankSnapshot> parseTanks(String json) {
    List<TankSnapshot> list = new ArrayList<>();
    for (JsonNode n : jsonMapper.readTree(json)) {
      list.add(
          new TankSnapshot(
              UUID.fromString(n.get("id").asText()),
              n.get("code").asText(),
              n.get("name").asText(),
              n.get("latitude").asDouble(),
              n.get("longitude").asDouble(),
              n.get("maxHeightMeters").asDouble(),
              n.get("maxCapacityM3").asDouble(),
              n.get("baselineInflowM3h").asDouble(),
              n.get("baselineOutflowM3h").asDouble(),
              round2(n.get("baselineInflowM3h").asDouble() / 3.6),
              round2(n.get("baselineOutflowM3h").asDouble() / 3.6),
              n.get("maxHeightMeters").asDouble() * 0.78,
              78.0,
              round2(n.get("maxCapacityM3").asDouble() * 0.78),
              null,
              round2(n.get("baselineInflowM3h").asDouble() - n.get("baselineOutflowM3h").asDouble()),
              n.path("dataConfidence").asText("ESTIMATED"),
              Instant.now()));
    }
    return list;
  }

  private List<TankSnapshot> parseTelemetryLatest(String json) {
    List<TankSnapshot> list = new ArrayList<>();
    for (JsonNode n : jsonMapper.readTree(json)) {
      list.add(
          new TankSnapshot(
              UUID.fromString(n.get("tankId").asText()),
              n.get("tankCode").asText(),
              n.get("tankCode").asText(),
              0.0,
              0.0,
              0.0,
              n.get("maxCapacityM3").asDouble(),
              n.get("inflowM3h").asDouble(),
              n.get("outflowM3h").asDouble(),
              n.get("inflowLs").asDouble(),
              n.get("outflowLs").asDouble(),
              n.get("levelMeters").asDouble(),
              n.get("levelPct").asDouble(),
              n.get("volumeM3").asDouble(),
              n.hasNonNull("etaMinutes") ? n.get("etaMinutes").asDouble() : null,
              n.get("netFlowM3h").asDouble(),
              "VERIFIED",
              Instant.parse(n.get("sampledAt").asText())));
    }
    return list;
  }

  private List<ZoneSnapshot> parseZones(String json) {
    List<ZoneSnapshot> list = new ArrayList<>();
    for (JsonNode n : jsonMapper.readTree(json)) {
      list.add(
          new ZoneSnapshot(
              UUID.fromString(n.get("id").asText()),
              n.get("code").asText(),
              n.get("name").asText(),
              UUID.fromString(n.get("tankId").asText()),
              n.get("polygonGeoJson").asText(),
              ServiceStatus.NORMAL,
              0,
              Instant.now()));
    }
    return list;
  }

  private List<AlertSnapshot> parseAlerts(String json) {
    List<AlertSnapshot> list = new ArrayList<>();
    for (JsonNode n : jsonMapper.readTree(json)) {
      list.add(
          new AlertSnapshot(
              UUID.fromString(n.get("id").asText()),
              n.get("scopeType").asText(),
              UUID.fromString(n.get("scopeId").asText()),
              n.hasNonNull("tankCode") ? n.get("tankCode").asText() : null,
              n.hasNonNull("zoneId") ? UUID.fromString(n.get("zoneId").asText()) : null,
              n.hasNonNull("zoneCode") ? n.get("zoneCode").asText() : null,
              n.hasNonNull("zoneName") ? n.get("zoneName").asText() : null,
              n.get("ruleType").asText(),
              n.get("severity").asText(),
              n.get("status").asText(),
              n.get("derivedZoneStatus").asText(),
              n.path("observedValue").asDouble(0.0),
              n.path("thresholdValue").asDouble(0.0),
              n.path("message").asText(""),
              n.path("publicMessage").asText(""),
              Instant.parse(n.get("openedAt").asText()),
              n.hasNonNull("resolvedAt") ? Instant.parse(n.get("resolvedAt").asText()) : null));
    }
    return list;
  }

  private List<ScheduledCutSnapshot> parseCuts(String json) {
    List<ScheduledCutSnapshot> list = new ArrayList<>();
    for (JsonNode n : jsonMapper.readTree(json)) {
      list.add(
          new ScheduledCutSnapshot(
              UUID.fromString(n.get("id").asText()),
              UUID.fromString(n.get("zoneId").asText()),
              n.get("zoneCode").asText(),
              n.get("zoneName").asText(),
              Instant.parse(n.get("startsAt").asText()),
              Instant.parse(n.get("endsAt").asText()),
              n.get("reason").asText(),
              n.get("status").asText()));
    }
    return list;
  }

  private static double round2(double value) {
    return Math.round(value * 100.0) / 100.0;
  }
}
