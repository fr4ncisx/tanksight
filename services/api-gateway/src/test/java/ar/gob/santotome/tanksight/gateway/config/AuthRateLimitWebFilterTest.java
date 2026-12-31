package ar.gob.santotome.tanksight.gateway.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.InetSocketAddress;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class AuthRateLimitWebFilterTest {

  private final GatewayProperties properties =
      new GatewayProperties(
          "TS_ACCESS",
          "XSRF-TOKEN",
          "/tmp/public.pem",
          "https://tanksight.localhost",
          "tanksight-api",
          List.of("https://tanksight.localhost"),
          2,
          60,
          4,
          60,
          10,
          60,
          5,
          60,
          6,
          60,
          7,
          60,
          8,
          60,
          9,
          60,
          5,
          30,
          2,
          List.of("172.28.0.0/24", "127.0.0.1/32"));

  private static void stubScript(
      ReactiveStringRedisTemplate redis, String key, Long... responses) {
    Flux<Long> flux = responses.length == 1 ? Flux.just(responses[0]) : Flux.just(responses[0]);
    if (responses.length > 1) {
      @SuppressWarnings("unchecked")
      Flux<Long>[] more = new Flux[responses.length - 1];
      for (int i = 1; i < responses.length; i++) {
        more[i - 1] = Flux.just(responses[i]);
      }
      when(redis.execute(
              eq(AuthRateLimitWebFilter.INCREMENT_WITH_TTL_SCRIPT), eq(List.of(key)), anyList()))
          .thenReturn(flux, more);
      return;
    }
    when(redis.execute(
            eq(AuthRateLimitWebFilter.INCREMENT_WITH_TTL_SCRIPT), eq(List.of(key)), anyList()))
        .thenReturn(flux);
  }

  @Test
  void returnsProblemJsonTooManyRequestsWhenAuthRateLimitExceeded() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    stubScript(redis, "tanksight:ratelimit:auth:203.0.113.10", 3L);

    AuthRateLimitWebFilter filter = new AuthRateLimitWebFilter(redis, properties);
    MockServerWebExchange exchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/v1/auth/login")
                .remoteAddress(new InetSocketAddress("172.28.0.5", 4321))
                .header("X-Forwarded-For", "203.0.113.10")
                .build());

    StepVerifier.create(filter.filter(exchange, ex -> Mono.empty())).verifyComplete();
    assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    assertThat(exchange.getResponse().getHeaders().getFirst(HttpHeaders.RETRY_AFTER))
        .isEqualTo("60");
    assertThat(exchange.getResponse().getHeaders().getFirst(HttpHeaders.CONTENT_TYPE))
        .isEqualTo("application/problem+json");
    assertThat(exchange.getResponse().getBodyAsString().block()).contains("RATE_LIMIT_EXCEEDED");
  }

  @Test
  void ignoresSpoofedForwardedForFromUntrustedPeer() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    stubScript(redis, "tanksight:ratelimit:auth:198.51.100.9", 2L);

    AuthRateLimitWebFilter filter = new AuthRateLimitWebFilter(redis, properties);
    MockServerWebExchange exchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/v1/auth/login")
                .remoteAddress(new InetSocketAddress("198.51.100.9", 4321))
                .header("X-Forwarded-For", "203.0.113.99")
                .build());

    StepVerifier.create(filter.filter(exchange, ex -> Mono.empty())).verifyComplete();
    assertThat(exchange.getResponse().getStatusCode()).isNull();
    verify(redis)
        .execute(
            eq(AuthRateLimitWebFilter.INCREMENT_WITH_TTL_SCRIPT),
            eq(List.of("tanksight:ratelimit:auth:198.51.100.9")),
            eq(List.of("60")));
  }

  @Test
  void picksRightmostUntrustedHopFromTrustedProxy() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    stubScript(redis, "tanksight:ratelimit:auth:198.51.100.44", 2L);

    AuthRateLimitWebFilter filter = new AuthRateLimitWebFilter(redis, properties);
    MockServerWebExchange exchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/v1/auth/login")
                .remoteAddress(new InetSocketAddress("172.28.0.2", 4321))
                .header("X-Forwarded-For", "203.0.113.7, 198.51.100.44, 172.28.0.1")
                .build());

    StepVerifier.create(filter.filter(exchange, ex -> Mono.empty())).verifyComplete();
    assertThat(exchange.getResponse().getStatusCode()).isNull();
    verify(redis)
        .execute(
            eq(AuthRateLimitWebFilter.INCREMENT_WITH_TTL_SCRIPT),
            eq(List.of("tanksight:ratelimit:auth:198.51.100.44")),
            eq(List.of("60")));
  }

  @Test
  void skipsRateLimitForUnmatchedRoutes() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    AuthRateLimitWebFilter filter = new AuthRateLimitWebFilter(redis, properties);
    MockServerWebExchange exchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/actuator/health").build());

    StepVerifier.create(filter.filter(exchange, ex -> Mono.empty())).verifyComplete();
    assertThat(exchange.getResponse().getStatusCode()).isNull();
  }

  @Test
  void rateLimitsPublicReadCitizenOperatorCrewAndAdminSeparately() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    stubScript(redis, "tanksight:ratelimit:public:198.51.100.5", 11L);
    stubScript(redis, "tanksight:ratelimit:citizen-read:198.51.100.5", 7L);
    stubScript(redis, "tanksight:ratelimit:citizen-write:198.51.100.5", 6L);
    stubScript(redis, "tanksight:ratelimit:operator:198.51.100.5", 8L);
    stubScript(redis, "tanksight:ratelimit:crew:198.51.100.5", 9L);
    stubScript(redis, "tanksight:ratelimit:admin:198.51.100.5", 10L);

    AuthRateLimitWebFilter filter = new AuthRateLimitWebFilter(redis, properties);

    for (MockServerHttpRequest req :
        List.of(
            MockServerHttpRequest.get("/api/v1/public/overview")
                .remoteAddress(new InetSocketAddress("198.51.100.5", 4321))
                .build(),
            MockServerHttpRequest.get("/api/v1/citizen/complaints")
                .remoteAddress(new InetSocketAddress("198.51.100.5", 4321))
                .build(),
            MockServerHttpRequest.post("/api/v1/citizen/complaints")
                .remoteAddress(new InetSocketAddress("198.51.100.5", 4321))
                .build(),
            MockServerHttpRequest.get("/api/v1/operator/dashboard")
                .remoteAddress(new InetSocketAddress("198.51.100.5", 4321))
                .build(),
            MockServerHttpRequest.get("/api/v1/crew/assignments")
                .remoteAddress(new InetSocketAddress("198.51.100.5", 4321))
                .build(),
            MockServerHttpRequest.get("/api/v1/admin/users")
                .remoteAddress(new InetSocketAddress("198.51.100.5", 4321))
                .build())) {
      MockServerWebExchange exchange = MockServerWebExchange.from(req);
      StepVerifier.create(filter.filter(exchange, ex -> Mono.empty())).verifyComplete();
      assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }
  }

  @Test
  void failsOpenOnPublicGetAndFailsClosedOnAuthAndMutationsWhenRedisErrors() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    when(redis.execute(eq(AuthRateLimitWebFilter.INCREMENT_WITH_TTL_SCRIPT), anyList(), anyList()))
        .thenReturn(Flux.error(new RuntimeException("redis unavailable")));

    AuthRateLimitWebFilter filter = new AuthRateLimitWebFilter(redis, properties);

    MockServerWebExchange publicExchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/v1/public/overview")
                .remoteAddress(new InetSocketAddress("198.51.100.5", 4321))
                .build());
    StepVerifier.create(filter.filter(publicExchange, ex -> Mono.empty())).verifyComplete();
    assertThat(publicExchange.getResponse().getStatusCode()).isNull();

    MockServerWebExchange authExchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/v1/auth/login")
                .remoteAddress(new InetSocketAddress("198.51.100.5", 4321))
                .build());
    StepVerifier.create(filter.filter(authExchange, ex -> Mono.empty())).verifyComplete();
    assertThat(authExchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    assertThat(authExchange.getResponse().getHeaders().getFirst(HttpHeaders.RETRY_AFTER))
        .isEqualTo("5");
    assertThat(authExchange.getResponse().getBodyAsString().block())
        .contains("SERVICE_UNAVAILABLE")
        .doesNotContain("redis unavailable");

    MockServerWebExchange citizenWrite =
        MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/v1/citizen/complaints")
                .remoteAddress(new InetSocketAddress("198.51.100.5", 4321))
                .build());
    StepVerifier.create(filter.filter(citizenWrite, ex -> Mono.empty())).verifyComplete();
    assertThat(citizenWrite.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
  }

  @Test
  void executesAtomicLuaScriptWithTtlWindowAndAllowsWithinLimit() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    stubScript(redis, "tanksight:ratelimit:auth:198.51.100.5", 1L);

    AuthRateLimitWebFilter filter = new AuthRateLimitWebFilter(redis, properties);
    MockServerWebExchange exchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/v1/auth/login")
                .remoteAddress(new InetSocketAddress("198.51.100.5", 4321))
                .build());

    StepVerifier.create(filter.filter(exchange, ex -> Mono.empty())).verifyComplete();
    assertThat(exchange.getResponse().getStatusCode()).isNull();
    verify(redis)
        .execute(
            eq(AuthRateLimitWebFilter.INCREMENT_WITH_TTL_SCRIPT),
            eq(List.of("tanksight:ratelimit:auth:198.51.100.5")),
            eq(List.of("60")));
  }

  @Test
  void handlesMissingRemoteAddressInvalidForwardedHopAndEmptyRedisResultSafely() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    when(redis.execute(
            eq(AuthRateLimitWebFilter.INCREMENT_WITH_TTL_SCRIPT),
            eq(List.of("tanksight:ratelimit:auth:unknown")),
            anyList()))
        .thenReturn(Flux.empty());
    stubScript(redis, "tanksight:ratelimit:auth:127.0.0.1", 2L);

    AuthRateLimitWebFilter filter = new AuthRateLimitWebFilter(redis, properties);
    MockServerWebExchange missingRemote =
        MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/v1/auth/login")
                .header("X-Forwarded-For", "203.0.113.10")
                .build());
    StepVerifier.create(filter.filter(missingRemote, ex -> Mono.empty())).verifyComplete();
    assertThat(missingRemote.getResponse().getStatusCode()).isNull();

    MockServerWebExchange invalidHop =
        MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/v1/auth/login")
                .remoteAddress(new InetSocketAddress("127.0.0.1", 4321))
                .header("X-Forwarded-For", "not-an-ip,  ")
                .build());
    StepVerifier.create(filter.filter(invalidHop, ex -> Mono.empty())).verifyComplete();
    assertThat(invalidHop.getResponse().getStatusCode()).isNull();
  }

  @Test
  void matchesPartialPrefixAndIpv6CidrsAndRejectsInvalidCidrConfig() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    stubScript(redis, "tanksight:ratelimit:auth:203.0.113.20", 2L);
    stubScript(redis, "tanksight:ratelimit:auth:198.51.100.127", 2L);

    GatewayProperties partialCidrProps =
        new GatewayProperties(
            "TS_ACCESS",
            "XSRF-TOKEN",
            "/tmp/public.pem",
            "https://tanksight.localhost",
            "tanksight-api",
            List.of("https://tanksight.localhost"),
            2,
            60,
            4,
            60,
            10,
            60,
            5,
            60,
            10,
            60,
            10,
            60,
            10,
            60,
            10,
            60,
            5,
            30,
            2,
            List.of("198.51.100.128/25", "10.0.0.1", "::1/128"));
    AuthRateLimitWebFilter filter = new AuthRateLimitWebFilter(redis, partialCidrProps);

    MockServerWebExchange matchedHalf =
        MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/v1/auth/login")
                .remoteAddress(new InetSocketAddress("198.51.100.129", 4321))
                .header("X-Forwarded-For", "203.0.113.20")
                .build());
    StepVerifier.create(filter.filter(matchedHalf, ex -> Mono.empty())).verifyComplete();
    verify(redis)
        .execute(
            eq(AuthRateLimitWebFilter.INCREMENT_WITH_TTL_SCRIPT),
            eq(List.of("tanksight:ratelimit:auth:203.0.113.20")),
            eq(List.of("60")));

    MockServerWebExchange unmatchedHalf =
        MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/v1/auth/login")
                .remoteAddress(new InetSocketAddress("198.51.100.127", 4321))
                .header("X-Forwarded-For", "203.0.113.21")
                .build());
    StepVerifier.create(filter.filter(unmatchedHalf, ex -> Mono.empty())).verifyComplete();
    verify(redis)
        .execute(
            eq(AuthRateLimitWebFilter.INCREMENT_WITH_TTL_SCRIPT),
            eq(List.of("tanksight:ratelimit:auth:198.51.100.127")),
            eq(List.of("60")));

    GatewayProperties badIpProps =
        new GatewayProperties(
            "TS_ACCESS",
            "XSRF-TOKEN",
            "/tmp/public.pem",
            "https://tanksight.localhost",
            "tanksight-api",
            List.of("https://tanksight.localhost"),
            2,
            60,
            4,
            60,
            10,
            60,
            5,
            60,
            10,
            60,
            10,
            60,
            10,
            60,
            10,
            60,
            5,
            30,
            2,
            List.of("bad-cidr"));
    assertThatThrownBy(() -> new AuthRateLimitWebFilter(redis, badIpProps))
        .isInstanceOf(IllegalArgumentException.class);

    GatewayProperties badPrefixProps =
        new GatewayProperties(
            "TS_ACCESS",
            "XSRF-TOKEN",
            "/tmp/public.pem",
            "https://tanksight.localhost",
            "tanksight-api",
            List.of("https://tanksight.localhost"),
            2,
            60,
            4,
            60,
            10,
            60,
            5,
            60,
            10,
            60,
            10,
            60,
            10,
            60,
            10,
            60,
            5,
            30,
            2,
            List.of("10.0.0.0/33"));
    assertThatThrownBy(() -> new AuthRateLimitWebFilter(redis, badPrefixProps))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void separatesAuthSessionBucketFromSensitiveAuthEndpoints() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    stubScript(redis, "tanksight:ratelimit:auth-session:198.51.100.8", 3L, 5L);

    AuthRateLimitWebFilter filter = new AuthRateLimitWebFilter(redis, properties);
    MockServerWebExchange allowedMe =
        MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/v1/auth/me")
                .remoteAddress(new InetSocketAddress("198.51.100.8", 4321))
                .build());
    StepVerifier.create(filter.filter(allowedMe, ex -> Mono.empty())).verifyComplete();
    assertThat(allowedMe.getResponse().getStatusCode()).isNull();

    MockServerWebExchange blockedRefresh =
        MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/v1/auth/refresh")
                .remoteAddress(new InetSocketAddress("198.51.100.8", 4321))
                .build());
    StepVerifier.create(filter.filter(blockedRefresh, ex -> Mono.empty())).verifyComplete();
    assertThat(blockedRefresh.getResponse().getStatusCode())
        .isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
  }

  @Test
  void propagatesDownstreamErrorsInsteadOfMappingThemToRedisUnavailable() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    stubScript(redis, "tanksight:ratelimit:public:198.51.100.5", 1L);

    AuthRateLimitWebFilter filter = new AuthRateLimitWebFilter(redis, properties);
    MockServerWebExchange exchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/v1/public/missing")
                .remoteAddress(new InetSocketAddress("198.51.100.5", 4321))
                .build());

    StepVerifier.create(
            filter.filter(exchange, ex -> Mono.error(new IllegalStateException("downstream-404"))))
        .expectErrorMessage("downstream-404")
        .verify();
  }
}
