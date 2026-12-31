package ar.gob.santotome.tanksight.simulator.infrastructure.out.client;

import ar.gob.santotome.tanksight.simulator.domain.model.SimulatedReading;
import ar.gob.santotome.tanksight.simulator.domain.port.TelemetryClientPort;
import ar.gob.santotome.tanksight.simulator.infrastructure.config.SimulatorProperties;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class RestTelemetryClientAdapter implements TelemetryClientPort {

  private static final Logger log = LoggerFactory.getLogger(RestTelemetryClientAdapter.class);

  private final RestClient restClient;

  public RestTelemetryClientAdapter(
      RestClient.Builder loadBalancedRestClientBuilder, SimulatorProperties properties) {
    this.restClient =
        loadBalancedRestClientBuilder.baseUrl(properties.telemetryServiceBaseUrl()).build();
  }

  @Override
  public void sendReading(SimulatedReading reading, String correlationId) {
    try {
      Map<String, Object> payload =
          Map.of(
              "tankId", reading.tankId().toString(),
              "sampledAt", reading.sampledAt().toString(),
              "inflowM3h", reading.inflowM3h(),
              "outflowM3h", reading.outflowM3h(),
              "levelMeters", reading.levelMeters(),
              "source", reading.source());
      restClient
          .post()
          .uri("/internal/v1/telemetry")
          .contentType(MediaType.APPLICATION_JSON)
          .header("X-Correlation-Id", correlationId)
          .body(payload)
          .retrieve()
          .toBodilessEntity();
    } catch (RestClientException ex) {
      log.warn("Failed to post simulated reading for tank {}", reading.tankCode(), ex);
    }
  }
}
