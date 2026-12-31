package ar.gob.santotome.tanksight.realtime.infrastructure.in.rest;

import ar.gob.santotome.tanksight.realtime.application.port.RealtimeHubUseCase;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.OperatorDashboardView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicOverviewView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicZoneView;
import ar.gob.santotome.tanksight.realtime.infrastructure.config.RealtimeProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/v1")
public class RealtimeController {

  private static final Logger log = LoggerFactory.getLogger(RealtimeController.class);

  private final RealtimeHubUseCase hubUseCase;
  private final RealtimeProperties properties;
  private final JsonMapper jsonMapper;
  private final SseConnectionLimiter connectionLimiter;

  public RealtimeController(
      RealtimeHubUseCase hubUseCase,
      RealtimeProperties properties,
      JsonMapper jsonMapper,
      SseConnectionLimiter connectionLimiter) {
    this.hubUseCase = hubUseCase;
    this.properties = properties;
    this.jsonMapper = jsonMapper;
    this.connectionLimiter = connectionLimiter;
  }

  @GetMapping("/public/overview")
  public Mono<PublicOverviewView> getPublicOverview() {
    return hubUseCase.getPublicOverview();
  }

  @GetMapping("/public/zones")
  public Mono<List<PublicZoneView>> getPublicZones() {
    return hubUseCase.getPublicZones();
  }

  @GetMapping(value = "/public/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public Flux<ServerSentEvent<String>> streamPublicEvents(ServerHttpRequest request) {
    String clientIp = acquireSlot(request, "/api/v1/public/stream");
    Mono<ServerSentEvent<String>> initial =
        hubUseCase
            .getPublicOverview()
            .map(
                summary ->
                    ServerSentEvent.<String>builder()
                        .id(UUID.randomUUID().toString())
                        .event("public-summary")
                        .data(jsonMapper.writeValueAsString(summary))
                        .build());

    Flux<ServerSentEvent<String>> heartbeat =
        Flux.interval(Duration.ofMillis(properties.heartbeatIntervalMs()))
            .map(
                tick ->
                    ServerSentEvent.<String>builder()
                        .event("heartbeat")
                        .data(jsonMapper.writeValueAsString(Map.of("ts", Instant.now().toString())))
                        .build());

    Flux<ServerSentEvent<String>> updates =
        hubUseCase
            .streamPublicEvents()
            .map(
                env ->
                    ServerSentEvent.<String>builder()
                        .id(env.id())
                        .event(env.eventType())
                        .data(jsonMapper.writeValueAsString(env.data()))
                        .build());

    return Flux.concat(initial, Flux.merge(heartbeat, updates))
        .doFinally(signal -> connectionLimiter.release(clientIp));
  }

  @GetMapping("/operator/dashboard")
  public Mono<OperatorDashboardView> getOperatorDashboard() {
    return hubUseCase.getOperatorDashboard();
  }

  @GetMapping(value = "/operator/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public Flux<ServerSentEvent<String>> streamOperatorEvents(ServerHttpRequest request) {
    String clientIp = acquireSlot(request, "/api/v1/operator/stream");
    Mono<ServerSentEvent<String>> initial =
        hubUseCase
            .getOperatorDashboard()
            .map(
                dashboard ->
                    ServerSentEvent.<String>builder()
                        .id(UUID.randomUUID().toString())
                        .event("operator-dashboard")
                        .data(jsonMapper.writeValueAsString(dashboard))
                        .build());

    Flux<ServerSentEvent<String>> heartbeat =
        Flux.interval(Duration.ofMillis(properties.heartbeatIntervalMs()))
            .map(
                tick ->
                    ServerSentEvent.<String>builder()
                        .event("heartbeat")
                        .data(jsonMapper.writeValueAsString(Map.of("ts", Instant.now().toString())))
                        .build());

    Flux<ServerSentEvent<String>> updates =
        hubUseCase
            .streamOperatorEvents()
            .map(
                env ->
                    ServerSentEvent.<String>builder()
                        .id(env.id())
                        .event(env.eventType())
                        .data(jsonMapper.writeValueAsString(env.data()))
                        .build());

    return Flux.concat(initial, Flux.merge(heartbeat, updates))
        .doFinally(signal -> connectionLimiter.release(clientIp));
  }

  private String acquireSlot(ServerHttpRequest request, String path) {
    String clientIp = connectionLimiter.resolveClientIp(request);
    if (!connectionLimiter.tryAcquire(clientIp)) {
      log.warn("event=SSE_LIMIT_EXCEEDED path={} clientIp={}", path, clientIp);
      throw new ResponseStatusException(
          HttpStatus.TOO_MANY_REQUESTS, "Too many concurrent SSE connections");
    }
    return clientIp;
  }
}
