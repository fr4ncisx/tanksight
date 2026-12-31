package ar.gob.santotome.tanksight.gateway.config;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.util.List;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

public final class AuthRateLimitWebFilter implements WebFilter {

  private static final Logger log = LoggerFactory.getLogger(AuthRateLimitWebFilter.class);
  private static final String RATE_LIMIT_PREFIX = "tanksight:ratelimit:";
  private static final long REDIS_ERROR_RETRY_AFTER_SECONDS = 5L;
  private static final Pattern IPV4_OR_IPV6_LITERAL = Pattern.compile("^[0-9a-fA-F:.]+$");
  static final DefaultRedisScript<Long> INCREMENT_WITH_TTL_SCRIPT = createIncrementScript();

  private final ReactiveStringRedisTemplate redisTemplate;
  private final GatewayProperties properties;
  private final List<CidrBlock> trustedProxyBlocks;

  public AuthRateLimitWebFilter(
      ReactiveStringRedisTemplate redisTemplate, GatewayProperties properties) {
    this.redisTemplate = redisTemplate;
    this.properties = properties;
    this.trustedProxyBlocks =
        properties.trustedProxyCidrs().stream().map(String::trim).map(CidrBlock::parse).toList();
  }

  private static DefaultRedisScript<Long> createIncrementScript() {
    DefaultRedisScript<Long> script = new DefaultRedisScript<>();
    script.setScriptText(
        "local current = redis.call('INCR', KEYS[1]) "
            + "if current == 1 or redis.call('TTL', KEYS[1]) < 0 then "
            + "redis.call('EXPIRE', KEYS[1], ARGV[1]) "
            + "end "
            + "return current");
    script.setResultType(Long.class);
    return script;
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
    String path = exchange.getRequest().getURI().getPath();
    HttpMethod method = exchange.getRequest().getMethod();
    RateLimitRule rule = resolveRule(path, method);
    if (rule == null) {
      return chain.filter(exchange);
    }

    String clientIp = resolveClientIp(exchange);
    String redisKey = RATE_LIMIT_PREFIX + rule.bucket() + ":" + clientIp;
    String correlationId =
        exchange.getAttributeOrDefault(
            CorrelationAndHeaderSanitizationFilter.CORRELATION_ATTRIBUTE, "unknown");

    return redisTemplate
        .execute(
            INCREMENT_WITH_TTL_SCRIPT,
            List.of(redisKey),
            List.of(String.valueOf(rule.windowSeconds())))
        .next()
        .defaultIfEmpty(0L)
        .map(count -> count > rule.maxRequests() ? CheckResult.LIMITED : CheckResult.ALLOW)
        .onErrorResume(
            ex -> {
              if (rule.failOpen()) {
                log.warn(
                    "event=RATE_LIMIT_REDIS_UNAVAILABLE mode=fail-open bucket={} method={} path={} correlationId={} error={}",
                    rule.bucket(),
                    method,
                    path,
                    correlationId,
                    ex.getClass().getSimpleName());
                return Mono.just(CheckResult.ALLOW);
              }
              log.error(
                  "event=RATE_LIMIT_REDIS_UNAVAILABLE mode=fail-closed bucket={} method={} path={} correlationId={} error={}",
                  rule.bucket(),
                  method,
                  path,
                  correlationId,
                  ex.getClass().getSimpleName());
              return Mono.just(CheckResult.REDIS_ERROR);
            })
        .flatMap(
            result ->
                switch (result) {
                  case ALLOW -> chain.filter(exchange);
                  case LIMITED -> {
                    log.warn(
                        "event=RATE_LIMIT_EXCEEDED bucket={} method={} path={} clientIp={} correlationId={}",
                        rule.bucket(),
                        method,
                        path,
                        clientIp,
                        correlationId);
                    yield GatewayProblemWriter.write(
                        exchange,
                        HttpStatus.TOO_MANY_REQUESTS,
                        "RATE_LIMIT_EXCEEDED",
                        "Too many requests. Please retry after "
                            + rule.windowSeconds()
                            + " seconds.",
                        rule.windowSeconds());
                  }
                  case REDIS_ERROR ->
                      GatewayProblemWriter.write(
                          exchange,
                          HttpStatus.SERVICE_UNAVAILABLE,
                          "SERVICE_UNAVAILABLE",
                          "Service temporarily unavailable. Please retry later.",
                          REDIS_ERROR_RETRY_AFTER_SECONDS);
                });
  }

  private enum CheckResult {
    ALLOW,
    LIMITED,
    REDIS_ERROR
  }

  private RateLimitRule resolveRule(String path, HttpMethod method) {
    if ("/api/v1/auth/me".equals(path)
        || "/api/v1/auth/refresh".equals(path)
        || "/api/v1/auth/logout".equals(path)) {
      return new RateLimitRule(
          "auth-session",
          properties.authSessionRateLimitMaxRequests(),
          properties.authSessionRateLimitWindowSeconds(),
          false);
    }
    if (path.startsWith("/api/v1/auth/")) {
      return new RateLimitRule(
          "auth",
          properties.authRateLimitMaxRequests(),
          properties.authRateLimitWindowSeconds(),
          false);
    }
    if (path.startsWith("/api/v1/citizen/complaints")
        && method != null
        && method != HttpMethod.GET
        && method != HttpMethod.HEAD
        && method != HttpMethod.OPTIONS) {
      return new RateLimitRule(
          "citizen-write",
          properties.citizenWriteRateLimitMaxRequests(),
          properties.citizenWriteRateLimitWindowSeconds(),
          false);
    }
    if (path.startsWith("/api/v1/citizen/")) {
      return new RateLimitRule(
          "citizen-read",
          properties.citizenReadRateLimitMaxRequests(),
          properties.citizenReadRateLimitWindowSeconds(),
          false);
    }
    if (path.startsWith("/api/v1/operator/")) {
      return new RateLimitRule(
          "operator",
          properties.operatorRateLimitMaxRequests(),
          properties.operatorRateLimitWindowSeconds(),
          false);
    }
    if (path.startsWith("/api/v1/crew/")) {
      return new RateLimitRule(
          "crew",
          properties.crewRateLimitMaxRequests(),
          properties.crewRateLimitWindowSeconds(),
          false);
    }
    if (path.startsWith("/api/v1/admin/")) {
      return new RateLimitRule(
          "admin",
          properties.adminRateLimitMaxRequests(),
          properties.adminRateLimitWindowSeconds(),
          false);
    }
    if (path.startsWith("/api/v1/public/") && HttpMethod.GET.equals(method)) {
      return new RateLimitRule(
          "public",
          properties.publicRateLimitMaxRequests(),
          properties.publicRateLimitWindowSeconds(),
          true);
    }
    return null;
  }

  private String resolveClientIp(ServerWebExchange exchange) {
    InetSocketAddress remote = exchange.getRequest().getRemoteAddress();
    String peerIp =
        remote == null || remote.getAddress() == null
            ? "unknown"
            : remote.getAddress().getHostAddress();
    if (!"unknown".equals(peerIp) && isTrustedProxy(peerIp)) {
      String forwarded = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
      if (forwarded != null && !forwarded.isBlank()) {
        String[] hops = forwarded.split(",");
        for (int i = hops.length - 1; i >= 0; i--) {
          String hop = hops[i].trim();
          if (IPV4_OR_IPV6_LITERAL.matcher(hop).matches() && !isTrustedProxy(hop)) {
            return hop;
          }
        }
      }
    }
    return peerIp;
  }

  private boolean isTrustedProxy(String ip) {
    byte[] candidate = parseNumericIp(ip);
    if (candidate == null) {
      return false;
    }
    for (CidrBlock block : trustedProxyBlocks) {
      if (block.matches(candidate)) {
        return true;
      }
    }
    return false;
  }

  private static byte[] parseNumericIp(String ip) {
    if (!IPV4_OR_IPV6_LITERAL.matcher(ip).matches()) {
      return null;
    }
    try {
      return InetAddress.getByName(ip).getAddress();
    } catch (UnknownHostException ex) {
      return null;
    }
  }

  private record RateLimitRule(
      String bucket, long maxRequests, long windowSeconds, boolean failOpen) {}

  private record CidrBlock(byte[] network, int prefixLength) {

    static CidrBlock parse(String cidr) {
      int slash = cidr.indexOf('/');
      String ipPart = slash >= 0 ? cidr.substring(0, slash) : cidr;
      byte[] bytes = parseNumericIp(ipPart);
      if (bytes == null) {
        throw new IllegalArgumentException("Invalid trusted proxy CIDR: " + cidr);
      }
      int maxBits = bytes.length * 8;
      int prefix = slash >= 0 ? Integer.parseInt(cidr.substring(slash + 1)) : maxBits;
      if (prefix < 0 || prefix > maxBits) {
        throw new IllegalArgumentException("Invalid CIDR prefix length: " + cidr);
      }
      return new CidrBlock(bytes, prefix);
    }

    boolean matches(byte[] address) {
      if (address.length != network.length) {
        return false;
      }
      int fullBytes = prefixLength / 8;
      int remainingBits = prefixLength % 8;
      for (int i = 0; i < fullBytes; i++) {
        if (address[i] != network[i]) {
          return false;
        }
      }
      if (remainingBits == 0) {
        return true;
      }
      int mask = (0xFF << (8 - remainingBits)) & 0xFF;
      return (address[fullBytes] & mask) == (network[fullBytes] & mask);
    }
  }
}
