package ar.gob.santotome.tanksight.realtime.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ar.gob.santotome.tanksight.realtime.application.port.RealtimeHubUseCase;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.AlertSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.OperatorDashboardView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicOverviewView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicTankView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicZoneView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.StreamEnvelope;
import ar.gob.santotome.tanksight.realtime.domain.model.ServiceCondition;
import ar.gob.santotome.tanksight.realtime.domain.model.ServiceStatus;
import ar.gob.santotome.tanksight.realtime.infrastructure.config.RealtimeProperties;
import ar.gob.santotome.tanksight.realtime.infrastructure.in.messaging.RealtimeKafkaListeners;
import ar.gob.santotome.tanksight.realtime.infrastructure.in.rest.RealtimeController;
import ar.gob.santotome.tanksight.realtime.infrastructure.in.rest.SseConnectionLimiter;
import ar.gob.santotome.tanksight.realtime.infrastructure.out.cache.RedisSnapshotStoreAdapter;
import ar.gob.santotome.tanksight.realtime.infrastructure.out.client.WebClientBootstrapAdapter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import org.yaml.snakeyaml.Yaml;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import tools.jackson.databind.json.JsonMapper;

class RealtimeAdaptersAndContractTest {

  private static final Instant NOW = Instant.parse("2026-12-25T15:00:00Z");
  private final JsonMapper jsonMapper = JsonMapper.builder().build();
  private final RealtimeProperties props =
      new RealtimeProperties(
          "TS_ACCESS",
          "iss",
          "aud",
          "pub.pem",
          "http://network-service",
          "http://telemetry-service",
          "http://alerting-service",
          "telemetry.sampled.v1",
          "network.changed.v1",
          "alert.changed.v1",
          "complaint.changed.v1",
          15000,
          3000,
          300,
          5,
          20,
          List.of("172.28.0.0/24", "127.0.0.1/32"),
          "test-internal-service-token-at-least-32-bytes");

  @Test
  @SuppressWarnings("unchecked")
  void exposesRestAndSseEndpointsWithPublicTankMetadataAndMatchesOpenApi() throws IOException {
    RealtimeHubUseCase hub = mock(RealtimeHubUseCase.class);
    UUID tankId = UUID.randomUUID();
    PublicZoneView zone =
        new PublicZoneView(
            UUID.randomUUID(),
            "ZONE-NORTE",
            "Zona Norte",
            tankId,
            "{}",
            ServiceStatus.NORMAL,
            ServiceCondition.NORMAL_PRESSURE,
            0,
            NOW);
    PublicTankView tank =
        new PublicTankView(tankId, "TANK-CENTRAL", "Tanque Central", -31.66512, -60.77612, "VERIFIED");
    PublicOverviewView overview =
        new PublicOverviewView(
            NOW,
            ServiceCondition.NORMAL_PRESSURE,
            1,
            1,
            0,
            0,
            0,
            0,
            List.of(zone),
            List.of(tank),
            List.of(),
            List.of());
    OperatorDashboardView dashboard =
        new OperatorDashboardView(NOW, overview, List.of(), List.of(), List.of(), List.of());

    when(hub.getPublicOverview()).thenReturn(Mono.just(overview));
    when(hub.getPublicZones()).thenReturn(Mono.just(List.of(zone)));
    when(hub.getOperatorDashboard()).thenReturn(Mono.just(dashboard));
    when(hub.streamPublicEvents())
        .thenReturn(Flux.just(new StreamEnvelope("public-summary", "ev-1", NOW, overview)));
    when(hub.streamOperatorEvents())
        .thenReturn(Flux.just(new StreamEnvelope("telemetry", "ev-2", NOW, Map.of("tankCode", "CIST-NORTE"))));

    RealtimeController controller =
        new RealtimeController(hub, props, jsonMapper, new SseConnectionLimiter(props));
    WebTestClient client = WebTestClient.bindToController(controller).build();

    String body =
        client
            .get()
            .uri("/api/v1/public/overview")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    assertThat(body).contains("TANK-CENTRAL", "tankId", "-31.66512", "NORMAL_PRESSURE");
    assertThat(body)
        .doesNotContain(
            "etaMinutes",
            "levelPct",
            "levelMeters",
            "volumeM3",
            "inflowM3h",
            "outflowM3h",
            "totalInflowM3h",
            "totalOutflowM3h",
            "totalInflowLs",
            "totalOutflowLs");

    client
        .get()
        .uri("/api/v1/public/zones")
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$[0].code")
        .isEqualTo("ZONE-NORTE");

    client
        .get()
        .uri("/api/v1/operator/dashboard")
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.summary.totalZones")
        .isEqualTo(1);

    StepVerifier.create(
            controller
                .streamPublicEvents(MockServerHttpRequest.get("/api/v1/public/stream").build())
                .take(2))
        .assertNext((ServerSentEvent<String> e) -> assertThat(e.event()).isEqualTo("public-summary"))
        .assertNext((ServerSentEvent<String> e) -> assertThat(e.event()).isEqualTo("public-summary"))
        .verifyComplete();

    StepVerifier.create(
            controller
                .streamOperatorEvents(
                    MockServerHttpRequest.get("/api/v1/operator/stream").build())
                .take(2))
        .assertNext(
            (ServerSentEvent<String> e) -> assertThat(e.event()).isEqualTo("operator-dashboard"))
        .assertNext((ServerSentEvent<String> e) -> assertThat(e.event()).isEqualTo("telemetry"))
        .verifyComplete();

    Map<String, Object> spec =
        new Yaml().load(Files.readString(Path.of("../../contracts/openapi/realtime-service.v1.yaml")));
    Map<String, Object> paths = (Map<String, Object>) spec.get("paths");
    assertThat(paths)
        .containsKeys(
            "/api/v1/public/overview",
            "/api/v1/public/zones",
            "/api/v1/public/stream",
            "/api/v1/operator/dashboard",
            "/api/v1/operator/stream");
  }

  @Test
  void kafkaListenersParseTelemetryAlertNetworkAndComplaintEventsAndSkipMissingKeys() {
    RealtimeHubUseCase hub = mock(RealtimeHubUseCase.class);
    RealtimeKafkaListeners listeners = new RealtimeKafkaListeners(hub, jsonMapper);
    UUID tankId = UUID.randomUUID();
    UUID alertId = UUID.randomUUID();
    UUID scopeId = UUID.randomUUID();
    UUID zoneId = UUID.randomUUID();

    listeners.onTelemetrySampled("{\"data\":{}}");
    listeners.onAlertChanged("{\"data\":{}}");
    verifyNoInteractions(hub);

    listeners.onTelemetrySampled(
        "{\"data\":{\"tankId\":\""
            + tankId
            + "\",\"inflowM3h\":100.0,\"outflowM3h\":80.0,\"inflowLs\":27.8,\"outflowLs\":22.2,"
            + "\"levelMeters\":4.0,\"levelPct\":66.7,\"volumeM3\":800.0,\"etaMinutes\":null,"
            + "\"netFlowM3h\":20.0,\"sampledAt\":\"2026-12-25T15:00:00Z\"}}");
    verify(hub)
        .applyTelemetrySample(
            eq(tankId), eq(100.0), eq(80.0), eq(27.8), eq(22.2), eq(4.0), eq(66.7), eq(800.0),
            eq(null), eq(20.0), eq(NOW));

    listeners.onAlertChanged(
        "{\"data\":{\"alertId\":\""
            + alertId
            + "\",\"scopeType\":\"TANK\",\"scopeId\":\""
            + scopeId
            + "\",\"zoneId\":\""
            + zoneId
            + "\",\"zoneCode\":\"ZONE-NORTE\",\"zoneName\":\"Zona Norte\",\"ruleType\":\"LOW_LEVEL\","
            + "\"severity\":\"WARNING\",\"status\":\"OPEN\",\"derivedZoneStatus\":\"AT_RISK\","
            + "\"publicMessage\":\"Nivel bajo\",\"openedAt\":\"2026-12-25T15:00:00Z\",\"resolvedAt\":null}}");
    verify(hub).applyAlertChanged(any(AlertSnapshot.class));

    listeners.onNetworkChanged("{}");
    listeners.onComplaintChanged("{}");
    verify(hub, org.mockito.Mockito.times(2)).refreshNetworkState();
  }

  @Test
  @SuppressWarnings("unchecked")
  void redisSnapshotStoreSavesAndReadsPublicOverview() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    ReactiveValueOperations<String, String> ops = mock(ReactiveValueOperations.class);
    when(redis.opsForValue()).thenReturn(ops);
    PublicOverviewView view =
        new PublicOverviewView(
            NOW, ServiceCondition.NORMAL_PRESSURE, 0, 0, 0, 0, 0, 0, List.of(), List.of(), List.of(), List.of());
    String serialized = jsonMapper.writeValueAsString(view);
    when(ops.set("tanksight:realtime:public-overview", serialized, Duration.ofSeconds(300)))
        .thenReturn(Mono.just(true));
    when(ops.get("tanksight:realtime:public-overview")).thenReturn(Mono.just(serialized));

    RedisSnapshotStoreAdapter adapter = new RedisSnapshotStoreAdapter(redis, jsonMapper, props);
    StepVerifier.create(adapter.savePublicOverview(view)).verifyComplete();
    StepVerifier.create(adapter.getPublicOverview())
        .assertNext(read -> assertThat(read.updatedAt()).isEqualTo(NOW))
        .verifyComplete();
  }

  @Test
  void webClientBootstrapParsesTanksZonesAlertsCutsAndLatestTelemetry() {
    UUID tankId = UUID.randomUUID();
    UUID zoneId = UUID.randomUUID();
    UUID alertId = UUID.randomUUID();
    UUID cutId = UUID.randomUUID();

    ExchangeFunction exchange =
        request -> {
          String path = request.url().getPath();
          String json =
              switch (path) {
                case "/internal/v1/tanks" -> "[{\"id\":\""
                    + tankId
                    + "\",\"code\":\"CIST-1\",\"name\":\"Cisterna 1\",\"latitude\":-31.6,"
                    + "\"longitude\":-60.7,\"maxHeightMeters\":6.0,\"maxCapacityM3\":1000.0,"
                    + "\"baselineInflowM3h\":100.0,\"baselineOutflowM3h\":80.0}]";
                case "/internal/v1/zones" -> "[{\"id\":\""
                    + zoneId
                    + "\",\"code\":\"Z-1\",\"name\":\"Zona 1\",\"tankId\":\""
                    + tankId
                    + "\",\"polygonGeoJson\":\"{}\"}]";
                case "/internal/v1/alerts/active" -> "[{\"id\":\""
                    + alertId
                    + "\",\"scopeType\":\"TANK\",\"scopeId\":\""
                    + tankId
                    + "\",\"tankCode\":\"CIST-1\",\"zoneId\":\""
                    + zoneId
                    + "\",\"zoneCode\":\"Z-1\",\"zoneName\":\"Zona 1\",\"ruleType\":\"LOW_LEVEL\","
                    + "\"severity\":\"WARNING\",\"status\":\"OPEN\",\"derivedZoneStatus\":\"AT_RISK\","
                    + "\"openedAt\":\"2026-12-25T15:00:00Z\",\"resolvedAt\":null}]";
                case "/internal/v1/scheduled-cuts/active" -> "[{\"id\":\""
                    + cutId
                    + "\",\"zoneId\":\""
                    + zoneId
                    + "\",\"zoneCode\":\"Z-1\",\"zoneName\":\"Zona 1\","
                    + "\"startsAt\":\"2026-12-25T14:00:00Z\",\"endsAt\":\"2026-12-25T16:00:00Z\","
                    + "\"reason\":\"Obra\",\"status\":\"SCHEDULED\"}]";
                case "/internal/v1/telemetry/latest" -> "[{\"tankId\":\""
                    + tankId
                    + "\",\"tankCode\":\"CIST-1\",\"maxCapacityM3\":1000.0,\"inflowM3h\":90.0,"
                    + "\"outflowM3h\":110.0,\"inflowLs\":25.0,\"outflowLs\":30.5,\"levelMeters\":3.5,"
                    + "\"levelPct\":58.3,\"volumeM3\":583.0,\"etaMinutes\":1749.0,\"netFlowM3h\":-20.0,"
                    + "\"sampledAt\":\"2026-12-25T15:00:00Z\"}]";
                default -> "[]";
              };
          return Mono.just(
              ClientResponse.create(HttpStatus.OK)
                  .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                  .body(json)
                  .build());
        };

    WebClient.Builder builder = WebClient.builder().exchangeFunction(exchange);
    WebClientBootstrapAdapter adapter = new WebClientBootstrapAdapter(builder, props, jsonMapper);

    StepVerifier.create(adapter.fetchTanks())
        .assertNext(l -> assertThat(l.get(0).code()).isEqualTo("CIST-1"))
        .verifyComplete();
    StepVerifier.create(adapter.fetchZones())
        .assertNext(l -> assertThat(l.get(0).code()).isEqualTo("Z-1"))
        .verifyComplete();
    StepVerifier.create(adapter.fetchActiveAlerts())
        .assertNext(l -> assertThat(l.get(0).id()).isEqualTo(alertId))
        .verifyComplete();
    StepVerifier.create(adapter.fetchActiveCuts())
        .assertNext(l -> assertThat(l.get(0).id()).isEqualTo(cutId))
        .verifyComplete();
    StepVerifier.create(adapter.fetchLatestTelemetry())
        .assertNext(l -> assertThat(l.get(0).etaMinutes()).isEqualTo(1749.0))
        .verifyComplete();
  }
}
