package ar.gob.santotome.tanksight.complaints.infrastructure.out.client;

import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.CustomerSnapshot;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ZoneRef;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.CustomerProfileClientPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.ZoneLookupClientPort;
import ar.gob.santotome.tanksight.complaints.infrastructure.config.ComplaintsProperties;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class InternalRestLookupAdapters
    implements CustomerProfileClientPort, ZoneLookupClientPort {

  private static final Logger log = LoggerFactory.getLogger(InternalRestLookupAdapters.class);

  private final RestClient identityClient;
  private final RestClient networkClient;
  private final JsonMapper jsonMapper;

  public InternalRestLookupAdapters(
      RestClient.Builder loadBalancedRestClientBuilder,
      ComplaintsProperties properties,
      JsonMapper jsonMapper) {
    this.identityClient =
        loadBalancedRestClientBuilder.baseUrl(properties.identityServiceBaseUrl()).build();
    this.networkClient =
        loadBalancedRestClientBuilder.baseUrl(properties.networkServiceBaseUrl()).build();
    this.jsonMapper = jsonMapper;
  }

  @Override
  public Optional<CustomerSnapshot> findByUserId(UUID userId) {
    try {
      String body =
          identityClient
              .get()
              .uri("/internal/v1/customers/by-user/{userId}", userId)
              .retrieve()
              .body(String.class);
      if (body == null || body.isBlank()) {
        return Optional.empty();
      }
      JsonNode n = jsonMapper.readTree(body);
      return Optional.of(
          new CustomerSnapshot(
              n.get("customerNumber").asText(),
              n.get("address").asText(),
              n.get("zoneCode").asText()));
    } catch (RestClientException ex) {
      log.warn("Could not fetch customer profile for user {}", userId, ex);
      return Optional.empty();
    }
  }

  @Override
  public Optional<ZoneRef> findByCode(String zoneCode) {
    try {
      String body = networkClient.get().uri("/internal/v1/zones").retrieve().body(String.class);
      if (body == null || body.isBlank()) {
        return Optional.empty();
      }
      for (JsonNode n : jsonMapper.readTree(body)) {
        if (zoneCode.equalsIgnoreCase(n.get("code").asText())) {
          return Optional.of(
              new ZoneRef(
                  UUID.fromString(n.get("id").asText()),
                  n.get("code").asText(),
                  n.get("name").asText()));
        }
      }
      return Optional.empty();
    } catch (RestClientException ex) {
      log.warn("Could not resolve zone {}", zoneCode, ex);
      return Optional.empty();
    }
  }
}
