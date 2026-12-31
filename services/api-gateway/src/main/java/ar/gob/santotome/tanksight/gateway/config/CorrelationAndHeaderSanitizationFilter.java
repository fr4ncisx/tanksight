package ar.gob.santotome.tanksight.gateway.config;

import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

public final class CorrelationAndHeaderSanitizationFilter implements WebFilter {

  public static final String CORRELATION_HEADER = "X-Correlation-Id";
  public static final String CORRELATION_ATTRIBUTE = "correlationId";
  private static final Pattern VALID_CORRELATION_ID = Pattern.compile("^[A-Za-z0-9._-]{1,64}$");

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
    String incoming = exchange.getRequest().getHeaders().getFirst(CORRELATION_HEADER);
    String correlationId =
        (incoming == null || !VALID_CORRELATION_ID.matcher(incoming).matches())
            ? UUID.randomUUID().toString()
            : incoming;

    ServerHttpRequest mutated =
        exchange
            .getRequest()
            .mutate()
            .headers(
                headers -> {
                  headers.remove("X-User-Id");
                  headers.remove("X-User-Roles");
                  headers.remove("X-Forwarded-User");
                  headers.remove("X-Internal-Service-Token");
                  headers.set(CORRELATION_HEADER, correlationId);
                })
            .build();

    exchange.getAttributes().put(CORRELATION_ATTRIBUTE, correlationId);
    exchange.getResponse().getHeaders().set(CORRELATION_HEADER, correlationId);
    return chain.filter(exchange.mutate().request(mutated).build());
  }
}
