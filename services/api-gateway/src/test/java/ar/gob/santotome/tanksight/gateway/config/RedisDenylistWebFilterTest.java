package ar.gob.santotome.tanksight.gateway.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class RedisDenylistWebFilterTest {

  private static Jwt jwtWithId(String jti) {
    Jwt.Builder builder =
        Jwt.withTokenValue("tok")
            .header("alg", "RS256")
            .subject("user-1")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(60));
    if (jti != null) {
      builder.claim("jti", jti);
    }
    return builder.build();
  }

  @Test
  void rejectsRequestWhenTokenJtiIsDenylisted() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    when(redis.hasKey("tanksight:jwt:denylist:jti-revoked")).thenReturn(Mono.just(true));

    RedisDenylistWebFilter filter = new RedisDenylistWebFilter(redis);
    MockServerWebExchange exchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/operator/alerts").build());
    JwtAuthenticationToken auth = new JwtAuthenticationToken(jwtWithId("jti-revoked"), List.of());

    StepVerifier.create(
            filter
                .filter(exchange, ex -> Mono.empty())
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(auth)))
        .verifyComplete();

    assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void allowsRequestWhenTokenJtiIsNotDenylisted() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    when(redis.hasKey("tanksight:jwt:denylist:jti-active")).thenReturn(Mono.just(false));

    RedisDenylistWebFilter filter = new RedisDenylistWebFilter(redis);
    MockServerWebExchange exchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/operator/alerts").build());
    JwtAuthenticationToken auth = new JwtAuthenticationToken(jwtWithId("jti-active"), List.of());

    StepVerifier.create(
            filter
                .filter(exchange, ex -> Mono.empty())
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(auth)))
        .verifyComplete();

    assertThat(exchange.getResponse().getStatusCode()).isNull();
  }

  @Test
  void skipsRedisWhenAuthenticationIsMissingOrNonJwtOrMissingJti() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    RedisDenylistWebFilter filter = new RedisDenylistWebFilter(redis);
    MockServerWebExchange anonExchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/public/overview").build());

    StepVerifier.create(filter.filter(anonExchange, ex -> Mono.empty())).verifyComplete();
    assertThat(anonExchange.getResponse().getStatusCode()).isNull();

    MockServerWebExchange basicExchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/public/overview").build());
    StepVerifier.create(
            filter
                .filter(basicExchange, ex -> Mono.empty())
                .contextWrite(
                    ReactiveSecurityContextHolder.withAuthentication(
                        new UsernamePasswordAuthenticationToken("u", "p"))))
        .verifyComplete();
    assertThat(basicExchange.getResponse().getStatusCode()).isNull();

    MockServerWebExchange blankJtiExchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/operator/alerts").build());
    StepVerifier.create(
            filter
                .filter(blankJtiExchange, ex -> Mono.empty())
                .contextWrite(
                    ReactiveSecurityContextHolder.withAuthentication(
                        new JwtAuthenticationToken(jwtWithId("  "), List.of()))))
        .verifyComplete();
    assertThat(blankJtiExchange.getResponse().getStatusCode()).isNull();

    verifyNoInteractions(redis);
  }

  @Test
  void failsClosedWithServiceUnavailableWhenRedisErrors() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    when(redis.hasKey("tanksight:jwt:denylist:jti-err"))
        .thenReturn(Mono.error(new RuntimeException("redis down")));

    RedisDenylistWebFilter filter = new RedisDenylistWebFilter(redis);
    MockServerWebExchange exchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/operator/alerts").build());
    JwtAuthenticationToken auth = new JwtAuthenticationToken(jwtWithId("jti-err"), List.of());

    StepVerifier.create(
            filter
                .filter(exchange, ex -> Mono.empty())
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(auth)))
        .verifyComplete();

    assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    assertThat(exchange.getResponse().getHeaders().getFirst("Content-Type"))
        .isEqualTo("application/problem+json");
    assertThat(exchange.getResponse().getBodyAsString().block())
        .contains("SERVICE_UNAVAILABLE")
        .doesNotContain("redis down");
  }

  @Test
  void propagatesDownstreamErrorsInsteadOfMappingThemToRedisUnavailable() {
    ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
    RedisDenylistWebFilter filter = new RedisDenylistWebFilter(redis);
    MockServerWebExchange exchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/public/missing").build());

    StepVerifier.create(
            filter.filter(exchange, ex -> Mono.error(new IllegalStateException("downstream-404"))))
        .expectErrorMessage("downstream-404")
        .verify();
  }
}
