package ar.gob.santotome.tanksight.gateway.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class RouteCircuitBreakerGlobalFilterTest {

  private static GatewayProperties props(int threshold, long openSeconds, int halfOpenSuccesses) {
    return new GatewayProperties(
        "TS_ACCESS",
        "XSRF-TOKEN",
        "/tmp/public.pem",
        "https://tanksight.localhost",
        "tanksight-api",
        List.of("https://tanksight.localhost"),
        30,
        60,
        120,
        60,
        300,
        60,
        20,
        60,
        180,
        60,
        300,
        60,
        180,
        60,
        180,
        60,
        threshold,
        openSeconds,
        halfOpenSuccesses,
        List.of("172.28.0.0/24"));
  }

  private static MockServerWebExchange exchangeFor(String routeId, String path) {
    MockServerWebExchange exchange =
        MockServerWebExchange.from(MockServerHttpRequest.get(path).build());
    if (routeId != null) {
      Route route =
          Route.async()
              .id(routeId)
              .uri(URI.create("lb://downstream"))
              .predicate(ex -> true)
              .build();
      exchange.getAttributes().put(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR, route);
    }
    return exchange;
  }

  @Test
  void opensOnConsecutiveUpstreamFailuresAndRecoversAfterHalfOpenProbes() {
    MutableClock clock = new MutableClock(Instant.parse("2026-12-31T00:00:00Z"));
    RouteCircuitBreakerGlobalFilter filter =
        new RouteCircuitBreakerGlobalFilter(props(2, 30, 2), clock);

    GatewayFilterChain failing502 =
        ex -> {
          ex.getResponse().setStatusCode(HttpStatus.BAD_GATEWAY);
          return Mono.empty();
        };
    GatewayFilterChain okChain =
        ex -> {
          ex.getResponse().setStatusCode(HttpStatus.OK);
          return Mono.empty();
        };

    StepVerifier.create(filter.filter(exchangeFor("network-public-route", "/api/v1/public/zones"), failing502))
        .verifyComplete();
    StepVerifier.create(filter.filter(exchangeFor("network-public-route", "/api/v1/public/zones"), failing502))
        .verifyComplete();

    MockServerWebExchange blocked =
        exchangeFor("network-public-route", "/api/v1/public/zones");
    StepVerifier.create(filter.filter(blocked, okChain)).verifyComplete();
    assertThat(blocked.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    assertThat(blocked.getResponse().getHeaders().getFirst(HttpHeaders.RETRY_AFTER))
        .isEqualTo("30");
    assertThat(blocked.getResponse().getHeaders().getFirst(HttpHeaders.CONTENT_TYPE))
        .isEqualTo("application/problem+json");
    assertThat(blocked.getResponse().getBodyAsString().block()).contains("SERVICE_UNAVAILABLE");

    MockServerWebExchange otherRoute =
        exchangeFor("complaints-public-route", "/api/v1/public/complaint-categories");
    StepVerifier.create(filter.filter(otherRoute, okChain)).verifyComplete();
    assertThat(otherRoute.getResponse().getStatusCode()).isEqualTo(HttpStatus.OK);

    clock.advanceSeconds(31);
    StepVerifier.create(
            filter.filter(exchangeFor("network-public-route", "/api/v1/public/zones"), okChain))
        .verifyComplete();
    StepVerifier.create(
            filter.filter(exchangeFor("network-public-route", "/api/v1/public/zones"), okChain))
        .verifyComplete();

    MockServerWebExchange recovered =
        exchangeFor("network-public-route", "/api/v1/public/zones");
    StepVerifier.create(filter.filter(recovered, okChain)).verifyComplete();
    assertThat(recovered.getResponse().getStatusCode()).isEqualTo(HttpStatus.OK);
  }

  @Test
  void reopensFromHalfOpenOnFailureAndIgnoresClientErrorsAndStreams() {
    MutableClock clock = new MutableClock(Instant.parse("2026-12-31T00:00:00Z"));
    RouteCircuitBreakerGlobalFilter filter =
        new RouteCircuitBreakerGlobalFilter(props(1, 15, 1), clock);

    MockServerWebExchange noRoute = exchangeFor(null, "/actuator/health");
    StepVerifier.create(filter.filter(noRoute, ex -> Mono.empty())).verifyComplete();

    MockServerWebExchange stream = exchangeFor("realtime-public-route", "/api/v1/public/stream");
    StepVerifier.create(filter.filter(stream, ex -> Mono.error(new RuntimeException("disconnect"))))
        .expectErrorMessage("disconnect")
        .verify();

    MockServerWebExchange clientError =
        exchangeFor("complaints-citizen-route", "/api/v1/citizen/complaints/missing");
    StepVerifier.create(
            filter.filter(
                clientError, ex -> Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND))))
        .expectError(ResponseStatusException.class)
        .verify();

    MockServerWebExchange transportError =
        exchangeFor("complaints-citizen-route", "/api/v1/citizen/complaints");
    StepVerifier.create(
            filter.filter(transportError, ex -> Mono.error(new RuntimeException("connect failed"))))
        .verifyComplete();
    assertThat(transportError.getResponse().getStatusCode())
        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    assertThat(transportError.getResponse().getBodyAsString().block())
        .doesNotContain("connect failed");

    clock.advanceSeconds(16);
    MockServerWebExchange failedProbe =
        exchangeFor("complaints-citizen-route", "/api/v1/citizen/complaints");
    StepVerifier.create(
            filter.filter(
                failedProbe,
                ex -> {
                  ex.getResponse().setStatusCode(HttpStatus.INTERNAL_SERVER_ERROR);
                  return Mono.empty();
                }))
        .verifyComplete();

    MockServerWebExchange reopened =
        exchangeFor("complaints-citizen-route", "/api/v1/citizen/complaints");
    StepVerifier.create(filter.filter(reopened, ex -> Mono.empty())).verifyComplete();
    assertThat(reopened.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
  }

  @Test
  void escapesProblemJsonCharactersAndSkipsCommittedResponses() {
    MockServerWebExchange exchange = exchangeFor("r1", "/api/v1/public/zones");
    StepVerifier.create(
            GatewayProblemWriter.write(
                exchange,
                HttpStatus.TOO_MANY_REQUESTS,
                "RATE_LIMIT\"\\EXCEEDED",
                "Line1\nLine2\r\t",
                null))
        .verifyComplete();
    String body = exchange.getResponse().getBodyAsString().block();
    assertThat(body).contains("\\\"\\\\").contains("\\n").contains("\\r").contains("\\t");
    assertThat(exchange.getResponse().getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isNull();
    assertThat(new RouteCircuitBreakerGlobalFilter(props(5, 30, 2)).getOrder()).isEqualTo(10100);
  }

  @Test
  void rejectsConcurrentHalfOpenProbeAndReleasesOnCancel() {
    MutableClock clock = new MutableClock(Instant.parse("2026-12-31T00:00:00Z"));
    RouteCircuitBreakerGlobalFilter filter =
        new RouteCircuitBreakerGlobalFilter(props(1, 10, 1), clock);

    StepVerifier.create(
            filter.filter(
                exchangeFor("telemetry-operator-route", "/api/v1/operator/metrics/flow"),
                ex -> {
                  ex.getResponse().setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
                  return Mono.empty();
                }))
        .verifyComplete();

    clock.advanceSeconds(11);
    var slowProbe =
        filter
            .filter(
                exchangeFor("telemetry-operator-route", "/api/v1/operator/metrics/flow"),
                ex -> Mono.never())
            .subscribe();

    MockServerWebExchange concurrent =
        exchangeFor("telemetry-operator-route", "/api/v1/operator/metrics/flow");
    StepVerifier.create(filter.filter(concurrent, ex -> Mono.empty())).verifyComplete();
    assertThat(concurrent.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    assertThat(concurrent.getResponse().getHeaders().getFirst(HttpHeaders.RETRY_AFTER))
        .isEqualTo("1");

    slowProbe.dispose();

    MockServerWebExchange retryAfterCancel =
        exchangeFor("telemetry-operator-route", "/api/v1/operator/metrics/flow");
    StepVerifier.create(
            filter.filter(
                retryAfterCancel,
                ex -> {
                  ex.getResponse().setStatusCode(HttpStatus.OK);
                  return Mono.empty();
                }))
        .verifyComplete();
    assertThat(retryAfterCancel.getResponse().getStatusCode()).isEqualTo(HttpStatus.OK);
  }

  private static final class MutableClock extends Clock {

    private final AtomicReference<Instant> current;

    MutableClock(Instant initial) {
      this.current = new AtomicReference<>(initial);
    }

    void advanceSeconds(long seconds) {
      current.updateAndGet(now -> now.plusSeconds(seconds));
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return current.get();
    }
  }
}
