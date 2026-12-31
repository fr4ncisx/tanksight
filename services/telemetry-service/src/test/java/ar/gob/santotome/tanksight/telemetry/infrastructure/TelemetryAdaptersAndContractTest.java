package ar.gob.santotome.tanksight.telemetry.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ar.gob.santotome.tanksight.telemetry.domain.exception.TelemetryDomainException;
import ar.gob.santotome.tanksight.telemetry.domain.model.TankGeometryType;
import ar.gob.santotome.tanksight.telemetry.domain.model.TankSpec;
import ar.gob.santotome.tanksight.telemetry.domain.port.TankConfigPort;
import ar.gob.santotome.tanksight.telemetry.infrastructure.config.TelemetryProperties;
import ar.gob.santotome.tanksight.telemetry.infrastructure.in.messaging.NetworkChangedListener;
import ar.gob.santotome.tanksight.telemetry.infrastructure.in.rest.TelemetryExceptionHandler;
import ar.gob.santotome.tanksight.telemetry.infrastructure.out.client.RestTankConfigAdapter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.yaml.snakeyaml.Yaml;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class TelemetryAdaptersAndContractTest {

  private final JsonMapper jsonMapper = JsonMapper.builder().build();
  private final TelemetryProperties props =
      new TelemetryProperties(
          "TS_ACCESS",
          "iss",
          "aud",
          "pub.pem",
          50,
          "http://network-service",
          "network.changed.v1",
          "telemetry.sampled.v1",
          1000,
          50,
          3000,
          "test-internal-service-token-at-least-32-bytes");

  @Test
  void cachesTankConfigInvalidatesAndHandlesBlankOrRemoteErrors() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    RestTankConfigAdapter adapter = new RestTankConfigAdapter(builder, props, jsonMapper);
    UUID tankId = UUID.randomUUID();

    server
        .expect(requestTo("http://network-service/internal/v1/tanks/" + tankId))
        .andRespond(
            withSuccess(
                "{\"id\":\""
                    + tankId
                    + "\",\"code\":\"CIST-1\",\"geometryType\":\"CYLINDRICAL\","
                    + "\"radiusMeters\":5.0,\"baseAreaM2\":null,\"maxHeightMeters\":4.0,"
                    + "\"maxCapacityM3\":314.16,\"baselineInflowM3h\":100.0,"
                    + "\"baselineOutflowM3h\":90.0,\"active\":true}",
                MediaType.APPLICATION_JSON));

    Optional<TankSpec> first = adapter.findById(tankId);
    assertThat(first).isPresent();
    assertThat(first.get().geometryType()).isEqualTo(TankGeometryType.CYLINDRICAL);
    assertThat(adapter.findById(tankId)).isPresent();
    server.verify();

    adapter.invalidateCache();
    server.reset();
    server
        .expect(requestTo("http://network-service/internal/v1/tanks/" + tankId))
        .andRespond(withSuccess("  ", MediaType.APPLICATION_JSON));
    assertThat(adapter.findById(tankId)).isEmpty();

    server.reset();
    server
        .expect(requestTo("http://network-service/internal/v1/tanks/" + tankId))
        .andRespond(withServerError());
    assertThat(adapter.findById(tankId)).isEmpty();
  }

  @Test
  @SuppressWarnings("unchecked")
  void validatesListenerExceptionHandlerAndContracts() throws IOException {
    TankConfigPort port = mock(TankConfigPort.class);
    new NetworkChangedListener(port).onNetworkChanged("{}");
    verify(port).invalidateCache();

    TelemetryExceptionHandler handler = new TelemetryExceptionHandler();
    ProblemDetail domain =
        handler.handleDomainException(new TelemetryDomainException("ERR", "bad", 422));
    assertThat(domain.getStatus()).isEqualTo(422);
    assertThat(domain.getProperties()).containsEntry("code", "ERR");
    ProblemDetail validation =
        handler.handleValidationException(mock(MethodArgumentNotValidException.class));
    assertThat(validation.getStatus()).isEqualTo(400);

    Map<String, Object> spec =
        new Yaml().load(Files.readString(Path.of("../../contracts/openapi/telemetry-service.v1.yaml")));
    Map<String, Object> paths = (Map<String, Object>) spec.get("paths");
    assertThat(paths)
        .containsKeys(
            "/internal/v1/telemetry",
            "/internal/v1/telemetry/latest",
            "/api/v1/operator/metrics/flow");

    JsonNode schema =
        jsonMapper.readTree(
            Files.readString(Path.of("../../contracts/events/telemetry.sampled.v1.schema.json")));
    assertThat(schema.get("properties").get("type").get("const").asText())
        .isEqualTo("telemetry.sampled.v1");
    List<String> requiredData =
        schema.get("properties").get("data").get("required").valueStream()
            .map(JsonNode::asText)
            .toList();
    assertThat(requiredData).contains("readingId", "tankId", "levelPct", "volumeM3", "netFlowM3h");
  }
}
