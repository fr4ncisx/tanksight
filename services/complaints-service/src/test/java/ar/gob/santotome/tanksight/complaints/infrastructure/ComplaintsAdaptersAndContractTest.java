package ar.gob.santotome.tanksight.complaints.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ar.gob.santotome.tanksight.complaints.infrastructure.config.ComplaintsProperties;
import ar.gob.santotome.tanksight.complaints.infrastructure.out.client.InternalRestLookupAdapters;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.yaml.snakeyaml.Yaml;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ComplaintsAdaptersAndContractTest {

  private final JsonMapper jsonMapper = JsonMapper.builder().build();
  private final ComplaintsProperties props =
      new ComplaintsProperties(
          "TS_ACCESS",
          "XSRF-TOKEN",
          "iss",
          "aud",
          "pub.pem",
          50,
          "http://identity-service",
          "http://network-service",
          "complaint.changed.v1",
          false,
          "seed.json",
          1000,
          50,
          3000,
          "test-internal-service-token-at-least-32-bytes");

  @Test
  @SuppressWarnings("unchecked")
  void resolvesCustomerAndZoneHandlesBlankMissAndErrorsAndMatchesContracts() throws IOException {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    InternalRestLookupAdapters adapter = new InternalRestLookupAdapters(builder, props, jsonMapper);
    UUID userId = UUID.randomUUID();
    UUID zoneId = UUID.randomUUID();

    server
        .expect(requestTo("http://identity-service/internal/v1/customers/by-user/" + userId))
        .andRespond(
            withSuccess(
                "{\"customerNumber\":\"ST-101\",\"address\":\"Av 7 de Marzo\",\"zoneCode\":\"ZONE-CENTRO\"}",
                MediaType.APPLICATION_JSON));
    assertThat(adapter.findByUserId(userId)).isPresent();

    server.reset();
    server
        .expect(requestTo("http://identity-service/internal/v1/customers/by-user/" + userId))
        .andRespond(withSuccess("  ", MediaType.APPLICATION_JSON));
    assertThat(adapter.findByUserId(userId)).isEmpty();

    server.reset();
    server
        .expect(requestTo("http://identity-service/internal/v1/customers/by-user/" + userId))
        .andRespond(withServerError());
    assertThat(adapter.findByUserId(userId)).isEmpty();

    server.reset();
    server
        .expect(requestTo("http://network-service/internal/v1/zones"))
        .andRespond(
            withSuccess(
                "[{\"id\":\"" + zoneId + "\",\"code\":\"ZONE-CENTRO\",\"name\":\"Centro\"}]",
                MediaType.APPLICATION_JSON));
    assertThat(adapter.findByCode("zone-centro")).isPresent();

    server.reset();
    server
        .expect(requestTo("http://network-service/internal/v1/zones"))
        .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
    assertThat(adapter.findByCode("MISSING")).isEmpty();

    server.reset();
    server
        .expect(requestTo("http://network-service/internal/v1/zones"))
        .andRespond(withSuccess(" ", MediaType.APPLICATION_JSON));
    assertThat(adapter.findByCode("ZONE-CENTRO")).isEmpty();

    server.reset();
    server
        .expect(requestTo("http://network-service/internal/v1/zones"))
        .andRespond(withServerError());
    assertThat(adapter.findByCode("ZONE-CENTRO")).isEmpty();

    Map<String, Object> spec =
        new Yaml()
            .load(Files.readString(Path.of("../../contracts/openapi/complaints-service.v1.yaml")));
    Map<String, Object> paths = (Map<String, Object>) spec.get("paths");
    assertThat(paths)
        .containsKeys(
            "/api/v1/public/complaint-categories",
            "/api/v1/citizen/complaints",
            "/api/v1/operator/complaints",
            "/api/v1/crew/assignments");

    JsonNode schema =
        jsonMapper.readTree(
            Files.readString(Path.of("../../contracts/events/complaint.changed.v1.schema.json")));
    assertThat(schema.get("properties").get("type").get("const").asText())
        .isEqualTo("complaint.changed.v1");
  }
}
