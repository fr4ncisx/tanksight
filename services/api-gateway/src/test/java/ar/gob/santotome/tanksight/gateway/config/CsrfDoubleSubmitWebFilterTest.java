package ar.gob.santotome.tanksight.gateway.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class CsrfDoubleSubmitWebFilterTest {

  private final GatewayProperties properties =
      new GatewayProperties(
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
          120,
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
          5,
          30,
          2,
          List.of("172.28.0.0/24", "127.0.0.1/32"));

  private final CsrfDoubleSubmitWebFilter filter = new CsrfDoubleSubmitWebFilter(properties);

  @Test
  void rejectsPostWithoutMatchingCsrfHeader() {
    MockServerHttpRequest request =
        MockServerHttpRequest.post("/api/v1/citizen/complaints")
            .cookie(new HttpCookie("XSRF-TOKEN", "token-123"))
            .build();
    MockServerWebExchange exchange = MockServerWebExchange.from(request);

    StepVerifier.create(filter.filter(exchange, ex -> Mono.empty())).verifyComplete();
    assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
  }

  @Test
  void allowsPostWhenCsrfCookieMatchesHeader() {
    MockServerHttpRequest request =
        MockServerHttpRequest.post("/api/v1/citizen/complaints")
            .cookie(new HttpCookie("XSRF-TOKEN", "token-123"))
            .header("X-XSRF-TOKEN", "token-123")
            .build();
    MockServerWebExchange exchange = MockServerWebExchange.from(request);

    StepVerifier.create(filter.filter(exchange, ex -> Mono.empty())).verifyComplete();
    assertThat(exchange.getResponse().getStatusCode()).isNull();
  }

  @Test
  void allowsSafeGetWithoutCsrfToken() {
    MockServerHttpRequest request =
        MockServerHttpRequest.get("/api/v1/public/overview").build();
    MockServerWebExchange exchange = MockServerWebExchange.from(request);

    StepVerifier.create(filter.filter(exchange, ex -> Mono.empty())).verifyComplete();
    assertThat(exchange.getResponse().getStatusCode()).isNull();
  }

  @Test
  void rejectsRefreshWithoutMatchingCsrfHeader() {
    MockServerHttpRequest request =
        MockServerHttpRequest.post("/api/v1/auth/refresh")
            .cookie(new HttpCookie("XSRF-TOKEN", "token-123"))
            .build();
    MockServerWebExchange exchange = MockServerWebExchange.from(request);

    StepVerifier.create(filter.filter(exchange, ex -> Mono.empty())).verifyComplete();
    assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
  }

  @Test
  void rejectsMutationWhenCookieMissingBlankOrMismatched() {
    MockServerWebExchange noCookie =
        MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/v1/citizen/complaints")
                .header("X-XSRF-TOKEN", "token-123")
                .build());
    StepVerifier.create(filter.filter(noCookie, ex -> Mono.empty())).verifyComplete();
    assertThat(noCookie.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

    MockServerWebExchange blankCookie =
        MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/v1/citizen/complaints")
                .cookie(new HttpCookie("XSRF-TOKEN", "  "))
                .header("X-XSRF-TOKEN", "  ")
                .build());
    StepVerifier.create(filter.filter(blankCookie, ex -> Mono.empty())).verifyComplete();
    assertThat(blankCookie.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

    MockServerWebExchange mismatch =
        MockServerWebExchange.from(
            MockServerHttpRequest.delete("/api/v1/admin/zones/1")
                .cookie(new HttpCookie("XSRF-TOKEN", "token-a"))
                .header("X-XSRF-TOKEN", "token-b")
                .build());
    StepVerifier.create(filter.filter(mismatch, ex -> Mono.empty())).verifyComplete();
    assertThat(mismatch.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
  }

  @Test
  void exemptsLoginRegisterVerifyAndNonApiPaths() {
    for (String path :
        List.of(
            "/api/v1/auth/login",
            "/api/v1/auth/register",
            "/api/v1/auth/identity/verify",
            "/actuator/health")) {
      MockServerWebExchange exchange =
          MockServerWebExchange.from(MockServerHttpRequest.post(path).build());
      StepVerifier.create(filter.filter(exchange, ex -> Mono.empty())).verifyComplete();
      assertThat(exchange.getResponse().getStatusCode()).isNull();
    }
  }
}
