package ar.gob.santotome.tanksight.alerting.infrastructure.out.client;

import ar.gob.santotome.tanksight.alerting.domain.model.AlertRuleConfig;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertRuleType;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertSeverity;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.TankContext;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.ZoneContext;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.NetworkMetadataPort;
import ar.gob.santotome.tanksight.alerting.infrastructure.config.AlertingProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class RestNetworkMetadataAdapter implements NetworkMetadataPort {

  private static final Logger log = LoggerFactory.getLogger(RestNetworkMetadataAdapter.class);

  private final RestClient restClient;
  private final JsonMapper jsonMapper;
  private volatile List<AlertRuleConfig> cachedRules;
  private final Map<UUID, TankContext> tanksById = new ConcurrentHashMap<>();
  private final Map<UUID, ZoneContext> zonesByTank = new ConcurrentHashMap<>();
  private final Map<UUID, ZoneContext> zonesById = new ConcurrentHashMap<>();

  public RestNetworkMetadataAdapter(
      RestClient.Builder loadBalancedRestClientBuilder,
      AlertingProperties properties,
      JsonMapper jsonMapper) {
    this.restClient =
        loadBalancedRestClientBuilder.baseUrl(properties.networkServiceBaseUrl()).build();
    this.jsonMapper = jsonMapper;
  }

  @Override
  public List<AlertRuleConfig> getEnabledRules() {
    List<AlertRuleConfig> current = cachedRules;
    if (current != null) {
      return current;
    }
    try {
      String body = restClient.get().uri("/internal/v1/alert-rules").retrieve().body(String.class);
      if (body == null || body.isBlank()) {
        return List.of();
      }
      JsonNode array = jsonMapper.readTree(body);
      List<AlertRuleConfig> rules = new ArrayList<>();
      for (JsonNode n : array) {
        rules.add(
            new AlertRuleConfig(
                UUID.fromString(n.get("id").asText()),
                AlertRuleType.valueOf(n.get("ruleType").asText()),
                n.hasNonNull("tankId") ? UUID.fromString(n.get("tankId").asText()) : null,
                n.get("thresholdValue").asDouble(),
                n.hasNonNull("windowMinutes") ? n.get("windowMinutes").asInt() : null,
                n.get("confirmationReadings").asInt(),
                AlertSeverity.valueOf(n.get("severity").asText()),
                n.path("enabled").asBoolean(true)));
      }
      cachedRules = List.copyOf(rules);
      return cachedRules;
    } catch (RestClientException ex) {
      log.warn("Could not fetch alert rules from network-service", ex);
      return List.of();
    }
  }

  @Override
  public Optional<TankContext> findTank(UUID tankId) {
    if (tanksById.isEmpty()) {
      refreshTanks();
    }
    return Optional.ofNullable(tanksById.get(tankId));
  }

  @Override
  public Optional<ZoneContext> findZoneByTank(UUID tankId) {
    if (zonesByTank.isEmpty()) {
      refreshZones();
    }
    return Optional.ofNullable(zonesByTank.get(tankId));
  }

  @Override
  public Optional<ZoneContext> findZoneById(UUID zoneId) {
    if (zonesById.isEmpty()) {
      refreshZones();
    }
    return Optional.ofNullable(zonesById.get(zoneId));
  }

  @Override
  public void invalidateCache() {
    cachedRules = null;
    tanksById.clear();
    zonesByTank.clear();
    zonesById.clear();
  }

  private void refreshTanks() {
    try {
      String body = restClient.get().uri("/internal/v1/tanks").retrieve().body(String.class);
      if (body == null || body.isBlank()) {
        return;
      }
      for (JsonNode n : jsonMapper.readTree(body)) {
        TankContext ctx =
            new TankContext(
                UUID.fromString(n.get("id").asText()),
                n.get("code").asText(),
                n.get("baselineInflowM3h").asDouble(),
                n.get("baselineOutflowM3h").asDouble());
        tanksById.put(ctx.id(), ctx);
      }
    } catch (RestClientException ex) {
      log.warn("Could not fetch tanks from network-service", ex);
    }
  }

  private void refreshZones() {
    try {
      String body = restClient.get().uri("/internal/v1/zones").retrieve().body(String.class);
      if (body == null || body.isBlank()) {
        return;
      }
      for (JsonNode n : jsonMapper.readTree(body)) {
        ZoneContext ctx =
            new ZoneContext(
                UUID.fromString(n.get("id").asText()),
                n.get("code").asText(),
                n.get("name").asText(),
                UUID.fromString(n.get("tankId").asText()));
        zonesById.put(ctx.id(), ctx);
        zonesByTank.put(ctx.tankId(), ctx);
      }
    } catch (RestClientException ex) {
      log.warn("Could not fetch zones from network-service", ex);
    }
  }
}
