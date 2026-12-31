package ar.gob.santotome.tanksight.gateway.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class CorrelationAndHeaderSanitizationFilterTest {

  private final CorrelationAndHeaderSanitizationFilter filter =
      new CorrelationAndHeaderSanitizationFilter();

  @Test
  void generatesCorrelationIdAndStripsSpoofedIdentityAndInternalHeaders() {
    MockServerWebExchange exchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/v1/operator/alerts")
                .header("X-User-Id", "spoofed-id")
                .header("X-User-Roles", "ADMIN")
                .header("X-Forwarded-User", "root")
                .header("X-Internal-Service-Token", "spoofed-internal")
                .build());

    StepVerifier.create(
            filter.filter(
                exchange,
                mutated -> {
                  assertThat(mutated.getRequest().getHeaders().getFirst("X-User-Id")).isNull();
                  assertThat(mutated.getRequest().getHeaders().getFirst("X-User-Roles")).isNull();
                  assertThat(mutated.getRequest().getHeaders().getFirst("X-Forwarded-User"))
                      .isNull();
                  assertThat(
                          mutated.getRequest().getHeaders().getFirst("X-Internal-Service-Token"))
                      .isNull();
                  assertThat(mutated.getRequest().getHeaders().getFirst("X-Correlation-Id"))
                      .isNotBlank();
                  return Mono.empty();
                }))
        .verifyComplete();

    assertThat(exchange.getResponse().getHeaders().getFirst("X-Correlation-Id")).isNotBlank();
    assertThat(
            (String)
                exchange.getAttribute(CorrelationAndHeaderSanitizationFilter.CORRELATION_ATTRIBUTE))
        .isEqualTo(exchange.getResponse().getHeaders().getFirst("X-Correlation-Id"));
  }

  @Test
  void preservesValidIncomingCorrelationId() {
    MockServerWebExchange exchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/v1/public/overview")
                .header("X-Correlation-Id", "req-fixed_1.23")
                .build());

    StepVerifier.create(
            filter.filter(
                exchange,
                mutated -> {
                  assertThat(mutated.getRequest().getHeaders().getFirst("X-Correlation-Id"))
                      .isEqualTo("req-fixed_1.23");
                  return Mono.empty();
                }))
        .verifyComplete();

    assertThat(exchange.getResponse().getHeaders().getFirst("X-Correlation-Id"))
        .isEqualTo("req-fixed_1.23");
  }

  @Test
  void replacesBlankInvalidOrOversizedCorrelationIdWithGeneratedUuid() {
    for (String badValue : new String[] {"   ", "bad\r\nid", "x".repeat(65), "bad value!"}) {
      MockServerWebExchange exchange =
          MockServerWebExchange.from(
              MockServerHttpRequest.get("/api/v1/public/overview")
                  .header("X-Correlation-Id", badValue)
                  .build());

      StepVerifier.create(filter.filter(exchange, mutated -> Mono.empty())).verifyComplete();
      String generated = exchange.getResponse().getHeaders().getFirst("X-Correlation-Id");
      assertThat(UUID.fromString(generated)).isNotNull();
    }
  }
}
