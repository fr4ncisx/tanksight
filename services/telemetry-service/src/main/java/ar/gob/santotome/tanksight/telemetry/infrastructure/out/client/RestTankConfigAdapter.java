package ar.gob.santotome.tanksight.telemetry.infrastructure.out.client;

import ar.gob.santotome.tanksight.telemetry.domain.model.TankGeometryType;
import ar.gob.santotome.tanksight.telemetry.domain.model.TankSpec;
import ar.gob.santotome.tanksight.telemetry.domain.port.TankConfigPort;
import ar.gob.santotome.tanksight.telemetry.infrastructure.config.TelemetryProperties;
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
public class RestTankConfigAdapter implements TankConfigPort {

  private static final Logger log = LoggerFactory.getLogger(RestTankConfigAdapter.class);

  private final RestClient restClient;
  private final JsonMapper jsonMapper;
  private final ConcurrentHashMap<UUID, TankSpec> cache = new ConcurrentHashMap<>();

  public RestTankConfigAdapter(
      RestClient.Builder loadBalancedRestClientBuilder,
      TelemetryProperties properties,
      JsonMapper jsonMapper) {
    this.restClient =
        loadBalancedRestClientBuilder.baseUrl(properties.networkServiceBaseUrl()).build();
    this.jsonMapper = jsonMapper;
  }

  @Override
  public Optional<TankSpec> findById(UUID tankId) {
    TankSpec cached = cache.get(tankId);
    if (cached != null) {
      return Optional.of(cached);
    }
    try {
      String body =
          restClient.get().uri("/internal/v1/tanks/{id}", tankId).retrieve().body(String.class);
      if (body == null || body.isBlank()) {
        return Optional.empty();
      }
      JsonNode node = jsonMapper.readTree(body);
      TankSpec spec =
          new TankSpec(
              UUID.fromString(node.get("id").asText()),
              node.get("code").asText(),
              TankGeometryType.valueOf(node.get("geometryType").asText()),
              node.hasNonNull("radiusMeters") ? node.get("radiusMeters").asDouble() : null,
              node.hasNonNull("baseAreaM2") ? node.get("baseAreaM2").asDouble() : null,
              node.get("maxHeightMeters").asDouble(),
              node.get("maxCapacityM3").asDouble(),
              node.get("baselineInflowM3h").asDouble(),
              node.get("baselineOutflowM3h").asDouble(),
              node.path("active").asBoolean(true));
      cache.put(tankId, spec);
      return Optional.of(spec);
    } catch (RestClientException ex) {
      log.warn("Could not fetch tank config {} from network-service", tankId, ex);
      return Optional.empty();
    }
  }

  @Override
  public void invalidateCache() {
    cache.clear();
  }
}
