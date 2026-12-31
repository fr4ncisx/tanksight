package ar.gob.santotome.tanksight.gateway.config;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class RouteCircuitBreakerGlobalFilter implements GlobalFilter, Ordered {

  private static final Logger log =
      LoggerFactory.getLogger(RouteCircuitBreakerGlobalFilter.class);
  private static final int FILTER_ORDER = 10100;

  private final int failureThreshold;
  private final Duration openDuration;
  private final int halfOpenSuccessThreshold;
  private final Clock clock;
  private final ConcurrentHashMap<String, RouteBreaker> breakers = new ConcurrentHashMap<>();

  @Autowired
  public RouteCircuitBreakerGlobalFilter(GatewayProperties properties) {
    this(properties, Clock.systemUTC());
  }

  RouteCircuitBreakerGlobalFilter(GatewayProperties properties, Clock clock) {
    this.failureThreshold = properties.circuitBreakerFailureThreshold();
    this.openDuration = Duration.ofSeconds(properties.circuitBreakerOpenDurationSeconds());
    this.halfOpenSuccessThreshold = properties.circuitBreakerHalfOpenSuccessThreshold();
    this.clock = clock;
  }

  @Override
  public int getOrder() {
    return FILTER_ORDER;
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
    Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
    String path = exchange.getRequest().getURI().getPath();
    if (route == null || isStreamingPath(path)) {
      return chain.filter(exchange);
    }

    String routeId = route.getId();
    RouteBreaker breaker = breakers.computeIfAbsent(routeId, id -> new RouteBreaker());
    Admission decision = breaker.acquire(routeId, clock.instant(), openDuration);
    if (!decision.allowed()) {
      return GatewayProblemWriter.write(
          exchange,
          HttpStatus.SERVICE_UNAVAILABLE,
          "SERVICE_UNAVAILABLE",
          "Service temporarily unavailable. Please retry later.",
          decision.retryAfterSeconds());
    }

    AtomicBoolean completed = new AtomicBoolean(false);
    return chain
        .filter(exchange)
        .then(
            Mono.<Void>fromRunnable(
                () -> {
                  completed.set(true);
                  HttpStatusCode status = exchange.getResponse().getStatusCode();
                  if (status != null && status.is5xxServerError()) {
                    breaker.onFailure(
                        routeId, decision.probe(), clock.instant(), failureThreshold);
                  } else {
                    breaker.onSuccess(routeId, decision.probe(), halfOpenSuccessThreshold);
                  }
                }))
        .onErrorResume(
            ex -> {
              completed.set(true);
              if (ex instanceof ResponseStatusException rse
                  && rse.getStatusCode().is4xxClientError()) {
                breaker.onSuccess(routeId, decision.probe(), halfOpenSuccessThreshold);
                return Mono.<Void>error(ex);
              }
              breaker.onFailure(routeId, decision.probe(), clock.instant(), failureThreshold);
              if (!exchange.getResponse().isCommitted()) {
                return GatewayProblemWriter.write(
                    exchange,
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "SERVICE_UNAVAILABLE",
                    "Service temporarily unavailable. Please retry later.",
                    openDuration.toSeconds());
              }
              return Mono.<Void>error(ex);
            })
        .doOnCancel(
            () -> {
              if (!completed.get() && decision.probe()) {
                breaker.releaseProbe();
              }
            });
  }

  private static boolean isStreamingPath(String path) {
    return path != null && path.endsWith("/stream");
  }

  enum State {
    CLOSED,
    OPEN,
    HALF_OPEN
  }

  private record Admission(boolean allowed, boolean probe, long retryAfterSeconds) {}

  private static final class RouteBreaker {

    private State state = State.CLOSED;
    private int consecutiveFailures;
    private int halfOpenSuccesses;
    private boolean probeInFlight;
    private Instant openedAt = Instant.EPOCH;

    synchronized Admission acquire(String routeId, Instant now, Duration openDuration) {
      if (state == State.OPEN) {
        Duration elapsed = Duration.between(openedAt, now);
        if (elapsed.compareTo(openDuration) >= 0) {
          state = State.HALF_OPEN;
          halfOpenSuccesses = 0;
          probeInFlight = true;
          log.info("event=CIRCUIT_STATE_CHANGED routeId={} from=OPEN to=HALF_OPEN", routeId);
          return new Admission(true, true, 0L);
        }
        long remaining = Math.max(1L, openDuration.minus(elapsed).toSeconds());
        return new Admission(false, false, remaining);
      }
      if (state == State.HALF_OPEN) {
        if (probeInFlight) {
          return new Admission(false, false, 1L);
        }
        probeInFlight = true;
        return new Admission(true, true, 0L);
      }
      return new Admission(true, false, 0L);
    }

    synchronized void onSuccess(String routeId, boolean probe, int halfOpenSuccessThreshold) {
      if (probe && state == State.HALF_OPEN) {
        probeInFlight = false;
        halfOpenSuccesses++;
        if (halfOpenSuccesses >= halfOpenSuccessThreshold) {
          state = State.CLOSED;
          consecutiveFailures = 0;
          halfOpenSuccesses = 0;
          log.info("event=CIRCUIT_STATE_CHANGED routeId={} from=HALF_OPEN to=CLOSED", routeId);
        }
        return;
      }
      if (state == State.CLOSED) {
        consecutiveFailures = 0;
      }
    }

    synchronized void onFailure(
        String routeId, boolean probe, Instant now, int failureThreshold) {
      if (probe && state == State.HALF_OPEN) {
        probeInFlight = false;
        state = State.OPEN;
        openedAt = now;
        halfOpenSuccesses = 0;
        log.warn("event=CIRCUIT_STATE_CHANGED routeId={} from=HALF_OPEN to=OPEN", routeId);
        return;
      }
      if (state == State.CLOSED) {
        consecutiveFailures++;
        if (consecutiveFailures >= failureThreshold) {
          state = State.OPEN;
          openedAt = now;
          consecutiveFailures = 0;
          log.warn(
              "event=CIRCUIT_STATE_CHANGED routeId={} from=CLOSED to=OPEN threshold={}",
              routeId,
              failureThreshold);
        }
      }
    }

    synchronized void releaseProbe() {
      probeInFlight = false;
    }
  }
}
