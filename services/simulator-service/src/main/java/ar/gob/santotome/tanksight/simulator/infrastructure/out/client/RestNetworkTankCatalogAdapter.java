package ar.gob.santotome.tanksight.simulator.infrastructure.out.client;

import ar.gob.santotome.tanksight.simulator.domain.model.SimulatedTankConfig;
import ar.gob.santotome.tanksight.simulator.domain.port.TankCatalogClientPort;
import ar.gob.santotome.tanksight.simulator.infrastructure.config.SimulatorProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class RestNetworkTankCatalogAdapter implements TankCatalogClientPort {

  private static final Logger log = LoggerFactory.getLogger(RestNetworkTankCatalogAdapter.class);

  private final RestClient restClient;
  private final JsonMapper jsonMapper;

  public RestNetworkTankCatalogAdapter(
      RestClient.Builder loadBalancedRestClientBuilder,
      SimulatorProperties properties,
      JsonMapper jsonMapper) {
    this.restClient =
        loadBalancedRestClientBuilder.baseUrl(properties.networkServiceBaseUrl()).build();
    this.jsonMapper = jsonMapper;
  }

  @Override
  public List<SimulatedTankConfig> fetchActiveTanks() {
    try {
      String body = restClient.get().uri("/internal/v1/tanks").retrieve().body(String.class);
      if (body == null || body.isBlank()) {
        return List.of();
      }
      JsonNode array = jsonMapper.readTree(body);
      List<SimulatedTankConfig> tanks = new ArrayList<>();
      for (JsonNode node : array) {
        tanks.add(
            new SimulatedTankConfig(
                UUID.fromString(node.get("id").asText()),
                node.get("code").asText(),
                node.get("maxHeightMeters").asDouble(),
                node.get("maxCapacityM3").asDouble(),
                node.get("baselineInflowM3h").asDouble(),
                node.get("baselineOutflowM3h").asDouble(),
                node.path("active").asBoolean(true)));
      }
      return tanks;
    } catch (RestClientException ex) {
      log.warn("Could not fetch tanks from network-service", ex);
      return List.of();
    }
  }
}
