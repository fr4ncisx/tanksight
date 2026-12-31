package ar.gob.santotome.tanksight.gateway.config;

import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

public final class CsrfDoubleSubmitWebFilter implements WebFilter {

  private static final Logger log = LoggerFactory.getLogger(CsrfDoubleSubmitWebFilter.class);
  private static final Set<HttpMethod> SAFE_METHODS =
      Set.of(HttpMethod.GET, HttpMethod.HEAD, HttpMethod.OPTIONS, HttpMethod.TRACE);
  private static final Set<String> EXEMPT_PATHS =
      Set.of(
          "/api/v1/auth/customers/lookup",
          "/api/v1/auth/recovery",
          "/api/v1/auth/identity/verify",
          "/api/v1/auth/register",
          "/api/v1/auth/login");
  private static final String CSRF_HEADER = "X-XSRF-TOKEN";

  private final GatewayProperties properties;

  public CsrfDoubleSubmitWebFilter(GatewayProperties properties) {
    this.properties = properties;
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
    HttpMethod method = exchange.getRequest().getMethod();
    String path = exchange.getRequest().getURI().getPath();
    if (SAFE_METHODS.contains(method) || EXEMPT_PATHS.contains(path) || !path.startsWith("/api/")) {
      return chain.filter(exchange);
    }
    HttpCookie csrfCookie = exchange.getRequest().getCookies().getFirst(properties.csrfCookieName());
    String csrfHeader = exchange.getRequest().getHeaders().getFirst(CSRF_HEADER);
    if (csrfCookie == null
        || csrfCookie.getValue().isBlank()
        || csrfHeader == null
        || !csrfCookie.getValue().equals(csrfHeader)) {
      log.warn(
          "event=CSRF_REJECTED method={} path={} correlationId={}",
          method,
          path,
          exchange.getAttributeOrDefault(
              CorrelationAndHeaderSanitizationFilter.CORRELATION_ATTRIBUTE, "unknown"));
      exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
      return exchange.getResponse().setComplete();
    }
    return chain.filter(exchange);
  }
}
