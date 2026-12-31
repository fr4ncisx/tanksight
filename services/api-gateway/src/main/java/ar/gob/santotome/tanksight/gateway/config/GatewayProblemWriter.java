package ar.gob.santotome.tanksight.gateway.config;

import java.nio.charset.StandardCharsets;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

final class GatewayProblemWriter {

  private static final MediaType PROBLEM_JSON = MediaType.valueOf("application/problem+json");

  private GatewayProblemWriter() {}

  static Mono<Void> write(
      ServerWebExchange exchange,
      HttpStatus status,
      String code,
      String detail,
      Long retryAfterSeconds) {
    ServerHttpResponse response = exchange.getResponse();
    if (response.isCommitted()) {
      return Mono.empty();
    }
    response.setStatusCode(status);
    response.getHeaders().setContentType(PROBLEM_JSON);
    if (retryAfterSeconds != null && retryAfterSeconds > 0) {
      response.getHeaders().set(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
    }
    String json =
        "{\"type\":\"about:blank\",\"title\":\""
            + escapeJson(status.getReasonPhrase())
            + "\",\"status\":"
            + status.value()
            + ",\"code\":\""
            + escapeJson(code)
            + "\",\"detail\":\""
            + escapeJson(detail)
            + "\"}";
    DataBuffer buffer = response.bufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8));
    return response.writeWith(Mono.just(buffer));
  }

  private static String escapeJson(String value) {
    if (value == null) {
      return "";
    }
    StringBuilder out = new StringBuilder(value.length());
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      switch (c) {
        case '\\' -> out.append("\\\\");
        case '"' -> out.append("\\\"");
        case '\n' -> out.append("\\n");
        case '\r' -> out.append("\\r");
        case '\t' -> out.append("\\t");
        default -> out.append(c);
      }
    }
    return out.toString();
  }
}
