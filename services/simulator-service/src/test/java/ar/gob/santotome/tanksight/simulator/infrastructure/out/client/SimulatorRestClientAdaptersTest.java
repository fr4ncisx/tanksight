package ar.gob.santotome.tanksight.simulator.infrastructure.out.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ar.gob.santotome.tanksight.simulator.domain.model.SimulatedReading;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulatedTankConfig;
import ar.gob.santotome.tanksight.simulator.infrastructure.config.SimulatorProperties;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

class SimulatorRestClientAdaptersTest {

  private final SimulatorProperties properties =
      new SimulatorProperties(
          "TS_ACCESS",
          "XSRF-TOKEN",
          "iss",
          "aud",
          "p",
          "http://network-service",
          "http://telemetry-service",
          5000,
          true,
          3000,
          "test-internal-service-token-at-least-32-bytes");

  @Test
  void fetchesAndParsesActiveTanksAndHandlesBlankOrErrors() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    RestNetworkTankCatalogAdapter adapter =
        new RestNetworkTankCatalogAdapter(builder, properties, JsonMapper.builder().build());
    UUID tankId = UUID.randomUUID();

    server
        .expect(requestTo("http://network-service/internal/v1/tanks"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(
            withSuccess(
                "[{\"id\":\""
                    + tankId
                    + "\",\"code\":\"CIST-NORTE\",\"maxHeightMeters\":6.0,"
                    + "\"maxCapacityM3\":1200.0,\"baselineInflowM3h\":100.0,"
                    + "\"baselineOutflowM3h\":90.0,\"active\":true}]",
                MediaType.APPLICATION_JSON));
    List<SimulatedTankConfig> parsed = adapter.fetchActiveTanks();
    assertThat(parsed).hasSize(1);
    assertThat(parsed.get(0).id()).isEqualTo(tankId);
    assertThat(parsed.get(0).code()).isEqualTo("CIST-NORTE");

    server.reset();
    server
        .expect(requestTo("http://network-service/internal/v1/tanks"))
        .andRespond(withSuccess("   ", MediaType.APPLICATION_JSON));
    assertThat(adapter.fetchActiveTanks()).isEmpty();

    server.reset();
    server
        .expect(requestTo("http://network-service/internal/v1/tanks"))
        .andRespond(withServerError());
    assertThat(adapter.fetchActiveTanks()).isEmpty();
  }

  @Test
  void postsTelemetryReadingAndSwallowsRemoteErrorsGracefully() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    RestTelemetryClientAdapter adapter = new RestTelemetryClientAdapter(builder, properties);
    SimulatedReading reading =
        new SimulatedReading(
            UUID.randomUUID(),
            "CIST-NORTE",
            Instant.parse("2026-12-25T12:00:00Z"),
            100.0,
            90.0,
            4.5,
            "simulator:normal");

    server
        .expect(requestTo("http://telemetry-service/internal/v1/telemetry"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("X-Correlation-Id", "corr-xyz"))
        .andRespond(withSuccess());
    adapter.sendReading(reading, "corr-xyz");
    server.verify();

    server.reset();
    server
        .expect(requestTo("http://telemetry-service/internal/v1/telemetry"))
        .andRespond(withServerError());
    adapter.sendReading(reading, "corr-xyz");
    server.verify();
  }
}
