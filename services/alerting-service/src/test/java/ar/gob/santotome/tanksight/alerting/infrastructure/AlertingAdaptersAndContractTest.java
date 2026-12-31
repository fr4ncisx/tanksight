package ar.gob.santotome.tanksight.alerting.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ar.gob.santotome.tanksight.alerting.application.port.AlertingUseCase;
import ar.gob.santotome.tanksight.alerting.domain.exception.AlertingDomainException;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.NetworkMetadataPort;
import ar.gob.santotome.tanksight.alerting.infrastructure.config.AlertingProperties;
import ar.gob.santotome.tanksight.alerting.infrastructure.in.messaging.AlertingKafkaListeners;
import ar.gob.santotome.tanksight.alerting.infrastructure.in.rest.AlertingExceptionHandler;
import ar.gob.santotome.tanksight.alerting.infrastructure.out.client.RestNetworkMetadataAdapter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.yaml.snakeyaml.Yaml;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class AlertingAdaptersAndContractTest {

  private final JsonMapper jsonMapper = JsonMapper.builder().build();
  private final AlertingProperties props =
      new AlertingProperties(
          "TS_ACCESS",
          "XSRF-TOKEN",
          "iss",
          "aud",
          "pub.pem",
          50,
          "http://network-service",
          "telemetry.sampled.v1",
          "network.changed.v1",
          "complaint.changed.v1",
          "alert.changed.v1",
          1000,
          50,
          3000,
          "test-internal-service-token-at-least-32-bytes");

  @Test
  void cachesAndRefreshesRulesTanksZonesAndHandlesBlankOrErrors() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    RestNetworkMetadataAdapter adapter = new RestNetworkMetadataAdapter(builder, props, jsonMapper);
    UUID tankId = UUID.randomUUID();
    UUID zoneId = UUID.randomUUID();
    UUID ruleId = UUID.randomUUID();

    server
        .expect(requestTo("http://network-service/internal/v1/alert-rules"))
        .andRespond(
            withSuccess(
                "[{\"id\":\""
                    + ruleId
                    + "\",\"ruleType\":\"LOW_ETA\",\"tankId\":\""
                    + tankId
                    + "\",\"thresholdValue\":180.0,\"windowMinutes\":30,"
                    + "\"confirmationReadings\":2,\"severity\":\"WARNING\",\"enabled\":true}]",
                MediaType.APPLICATION_JSON));
    assertThat(adapter.getEnabledRules()).hasSize(1);
    assertThat(adapter.getEnabledRules()).hasSize(1);
    server.verify();

    server.reset();
    server
        .expect(requestTo("http://network-service/internal/v1/tanks"))
        .andRespond(
            withSuccess(
                "[{\"id\":\""
                    + tankId
                    + "\",\"code\":\"CIST-1\",\"baselineInflowM3h\":100.0,\"baselineOutflowM3h\":90.0}]",
                MediaType.APPLICATION_JSON));
    assertThat(adapter.findTank(tankId)).isPresent();

    server.reset();
    server
        .expect(requestTo("http://network-service/internal/v1/zones"))
        .andRespond(
            withSuccess(
                "[{\"id\":\""
                    + zoneId
                    + "\",\"code\":\"Z-1\",\"name\":\"Zona 1\",\"tankId\":\""
                    + tankId
                    + "\"}]",
                MediaType.APPLICATION_JSON));
    assertThat(adapter.findZoneByTank(tankId)).isPresent();
    assertThat(adapter.findZoneById(zoneId)).isPresent();

    adapter.invalidateCache();
    server.reset();
    server
        .expect(requestTo("http://network-service/internal/v1/alert-rules"))
        .andRespond(withServerError());
    assertThat(adapter.getEnabledRules()).isEmpty();
    server.reset();
    server
        .expect(requestTo("http://network-service/internal/v1/alert-rules"))
        .andRespond(withSuccess("  ", MediaType.APPLICATION_JSON));
    assertThat(adapter.getEnabledRules()).isEmpty();
    server.reset();
    server
        .expect(requestTo("http://network-service/internal/v1/tanks"))
        .andRespond(withServerError());
    assertThat(adapter.findTank(tankId)).isEmpty();
    server.reset();
    server
        .expect(requestTo("http://network-service/internal/v1/zones"))
        .andRespond(withServerError());
    assertThat(adapter.findZoneById(zoneId)).isEmpty();
  }

  @Test
  @SuppressWarnings("unchecked")
  void validatesKafkaListenersExceptionHandlerAndContracts() throws IOException {
    AlertingUseCase useCase = mock(AlertingUseCase.class);
    NetworkMetadataPort metadata = mock(NetworkMetadataPort.class);
    AlertingKafkaListeners listeners = new AlertingKafkaListeners(useCase, metadata, jsonMapper);
    UUID evId = UUID.randomUUID();
    UUID tankId = UUID.randomUUID();
    UUID zoneId = UUID.randomUUID();

    assertThatThrownBy(() -> listeners.onTelemetrySampled("{\"data\":{}}"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> listeners.onComplaintChanged("{\"data\":{}}"))
        .isInstanceOf(IllegalArgumentException.class);

    listeners.onTelemetrySampled(
        "{\"id\":\""
            + evId
            + "\",\"correlationId\":\"c1\",\"data\":{\"tankId\":\""
            + tankId
            + "\",\"tankCode\":\"T1\",\"sampledAt\":\"2026-12-25T12:00:00Z\","
            + "\"inflowM3h\":90.0,\"outflowM3h\":100.0,\"levelPct\":30.0,\"etaMinutes\":120.0}}");
    verify(useCase).evaluateTelemetry(any());

    listeners.onComplaintChanged(
        "{\"id\":\""
            + evId
            + "\",\"occurredAt\":\"2026-12-25T12:00:00Z\",\"data\":{\"zoneId\":\""
            + zoneId
            + "\",\"action\":\"UPDATED\"}}");
    verify(useCase, never()).evaluateComplaint(any());

    listeners.onComplaintChanged(
        "{\"id\":\""
            + evId
            + "\",\"occurredAt\":\"2026-12-25T12:00:00Z\",\"correlationId\":\"c2\","
            + "\"data\":{\"zoneId\":\""
            + zoneId
            + "\",\"action\":\"CREATED\"}}");
    verify(useCase).evaluateComplaint(any());

    listeners.onNetworkChanged("{}");
    verify(metadata).invalidateCache();

    ProblemDetail detail =
        new AlertingExceptionHandler()
            .handleDomainException(new AlertingDomainException("NF", "missing", 404));
    assertThat(detail.getStatus()).isEqualTo(404);
    assertThat(detail.getProperties()).containsEntry("code", "NF");

    Map<String, Object> spec =
        new Yaml().load(Files.readString(Path.of("../../contracts/openapi/alerting-service.v1.yaml")));
    Map<String, Object> paths = (Map<String, Object>) spec.get("paths");
    assertThat(paths)
        .containsKeys(
            "/api/v1/public/alerts",
            "/api/v1/operator/alerts",
            "/internal/v1/alerts/active");

    JsonNode schema =
        jsonMapper.readTree(
            Files.readString(Path.of("../../contracts/events/alert.changed.v1.schema.json")));
    assertThat(schema.get("properties").get("type").get("const").asText())
        .isEqualTo("alert.changed.v1");
  }
}
