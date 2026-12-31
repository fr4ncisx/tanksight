package ar.gob.santotome.tanksight.gateway.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

public final class RedisDenylistWebFilter implements WebFilter {

  private static final Logger log = LoggerFactory.getLogger(RedisDenylistWebFilter.class);
  private static final String DENYLIST_PREFIX = "tanksight:jwt:denylist:";

  private enum CheckResult {
    ALLOW,
    DENIED,
    REDIS_ERROR
  }

  private final ReactiveStringRedisTemplate redisTemplate;

  public RedisDenylistWebFilter(ReactiveStringRedisTemplate redisTemplate) {
    this.redisTemplate = redisTemplate;
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
    return ReactiveSecurityContextHolder.getContext()
        .map(ctx -> ctx.getAuthentication())
        .filter(JwtAuthenticationToken.class::isInstance)
        .cast(JwtAuthenticationToken.class)
        .map(JwtAuthenticationToken::getToken)
        .map(Jwt::getId)
        .filter(jti -> jti != null && !jti.isBlank())
        .flatMap(
            jti ->
                redisTemplate
                    .hasKey(DENYLIST_PREFIX + jti)
                    .map(revoked -> Boolean.TRUE.equals(revoked) ? CheckResult.DENIED : CheckResult.ALLOW)
                    .onErrorResume(
                        ex -> {
                          log.error(
                              "event=DENYLIST_REDIS_UNAVAILABLE mode=fail-closed method={} path={} correlationId={} error={}",
                              exchange.getRequest().getMethod(),
                              exchange.getRequest().getURI().getPath(),
                              exchange.getAttributeOrDefault(
                                  CorrelationAndHeaderSanitizationFilter.CORRELATION_ATTRIBUTE,
                                  "unknown"),
                              ex.getClass().getSimpleName());
                          return Mono.just(CheckResult.REDIS_ERROR);
                        }))
        .defaultIfEmpty(CheckResult.ALLOW)
        .flatMap(
            result ->
                switch (result) {
                  case ALLOW -> chain.filter(exchange);
                  case DENIED -> {
                    log.warn(
                        "event=DENYLIST_REJECTED method={} path={} correlationId={}",
                        exchange.getRequest().getMethod(),
                        exchange.getRequest().getURI().getPath(),
                        exchange.getAttributeOrDefault(
                            CorrelationAndHeaderSanitizationFilter.CORRELATION_ATTRIBUTE,
                            "unknown"));
                    exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                    yield exchange.getResponse().setComplete();
                  }
                  case REDIS_ERROR ->
                      GatewayProblemWriter.write(
                          exchange,
                          HttpStatus.SERVICE_UNAVAILABLE,
                          "SERVICE_UNAVAILABLE",
                          "Service temporarily unavailable. Please retry later.",
                          5L);
                });
  }
}
