package ar.gob.santotome.tanksight.realtime.infrastructure.in.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import ar.gob.santotome.tanksight.realtime.application.port.RealtimeHubUseCase;
import ar.gob.santotome.tanksight.realtime.infrastructure.config.RealtimeProperties;
import ar.gob.santotome.tanksight.realtime.infrastructure.in.messaging.RealtimeKafkaListeners;
import java.net.InetSocketAddress;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

class SseConnectionLimiterAndErrorsTest {

  private static RealtimeProperties props(int perIp, int total, List<String> cidrs) {
    return new RealtimeProperties(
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
        perIp,
        total,
        cidrs,
        "test-internal-service-token-at-least-32-bytes");
  }

  @Test
  void enforcesPerIpAndTotalLimitsAndReleasesCleanly() {
    SseConnectionLimiter limiter =
        new SseConnectionLimiter(props(2, 3, List.of("172.28.0.0/24", "10.0.0.1", "::1/128")));

    assertThat(limiter.tryAcquire("198.51.100.1")).isTrue();
    assertThat(limiter.tryAcquire("198.51.100.1")).isTrue();
    assertThat(limiter.tryAcquire("198.51.100.1")).isFalse();
    assertThat(limiter.tryAcquire("198.51.100.2")).isTrue();
    assertThat(limiter.tryAcquire("198.51.100.3")).isFalse();

    limiter.release("198.51.100.1");
    limiter.release("198.51.100.1");
    limiter.release("198.51.100.1");
    assertThat(limiter.tryAcquire("198.51.100.3")).isTrue();
  }

  @Test
  void resolvesClientIpSafelyAndRejectsInvalidCidrs() {
    SseConnectionLimiter limiter =
        new SseConnectionLimiter(props(2, 10, List.of("172.28.0.128/25", "::1/128")));

    MockServerHttpRequest trusted =
        MockServerHttpRequest.get("/api/v1/public/stream")
            .remoteAddress(new InetSocketAddress("172.28.0.129", 1234))
            .header("X-Forwarded-For", "203.0.113.1, 198.51.100.9, 172.28.0.130")
            .build();
    assertThat(limiter.resolveClientIp(trusted)).isEqualTo("198.51.100.9");

    MockServerHttpRequest untrusted =
        MockServerHttpRequest.get("/api/v1/public/stream")
            .remoteAddress(new InetSocketAddress("172.28.0.127", 1234))
            .header("X-Forwarded-For", "203.0.113.99")
            .build();
    assertThat(limiter.resolveClientIp(untrusted)).isEqualTo("172.28.0.127");

    MockServerHttpRequest noRemote = MockServerHttpRequest.get("/api/v1/public/stream").build();
    assertThat(limiter.resolveClientIp(noRemote)).isEqualTo("unknown");

    MockServerHttpRequest invalidHop =
        MockServerHttpRequest.get("/api/v1/public/stream")
            .remoteAddress(new InetSocketAddress("172.28.0.129", 1234))
            .header("X-Forwarded-For", "not-an-ip")
            .build();
    assertThat(limiter.resolveClientIp(invalidHop)).isEqualTo("172.28.0.129");

    assertThatThrownBy(() -> new SseConnectionLimiter(props(2, 10, List.of("bad-ip"))))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new SseConnectionLimiter(props(2, 10, List.of("10.0.0.0/99"))))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void sanitizesErrorResponsesWithoutLeakingInternals() {
    RealtimeExceptionHandler handler = new RealtimeExceptionHandler();

    ProblemDetail tooMany =
        handler.handleResponseStatus(
            new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many SSE"));
    assertThat(tooMany.getStatus()).isEqualTo(429);
    assertThat(tooMany.getDetail()).isEqualTo("Too many SSE");

    ProblemDetail serverStatus =
        handler.handleResponseStatus(
            new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "secret sql error"));
    assertThat(serverStatus.getStatus()).isEqualTo(500);
    assertThat(serverStatus.getDetail()).isEqualTo("Internal server error");

    ProblemDetail unexpected = handler.handleUnexpected(new RuntimeException("secret stack"));
    assertThat(unexpected.getStatus()).isEqualTo(500);
    assertThat(unexpected.getDetail()).isEqualTo("Internal server error");
  }

  @Test
  void rejectsSseWhenSlotExhaustedAndIgnoresMalformedKafkaPayloads() {
    RealtimeProperties p = props(1, 1, List.of("127.0.0.1/32"));
    SseConnectionLimiter limiter = new SseConnectionLimiter(p);
    RealtimeHubUseCase hub = mock(RealtimeHubUseCase.class);
    JsonMapper mapper = JsonMapper.builder().build();
    RealtimeController controller = new RealtimeController(hub, p, mapper, limiter);

    assertThat(limiter.tryAcquire("198.51.100.5")).isTrue();
    MockServerHttpRequest req =
        MockServerHttpRequest.get("/api/v1/public/stream")
            .remoteAddress(new InetSocketAddress("198.51.100.5", 4000))
            .build();
    assertThatThrownBy(() -> controller.streamPublicEvents(req))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("429");

    RealtimeKafkaListeners listeners = new RealtimeKafkaListeners(hub, mapper);
    assertThatCode(() -> listeners.onTelemetrySampled("{not-json")).doesNotThrowAnyException();
    assertThatCode(() -> listeners.onAlertChanged("{not-json")).doesNotThrowAnyException();
  }
}
