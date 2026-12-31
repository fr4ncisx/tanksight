package ar.gob.santotome.tanksight.realtime.infrastructure.in.rest;

import ar.gob.santotome.tanksight.realtime.infrastructure.config.RealtimeProperties;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;

@Component
public final class SseConnectionLimiter {

  private static final Pattern IPV4_OR_IPV6_LITERAL = Pattern.compile("^[0-9a-fA-F:.]+$");

  private final int maxPerIp;
  private final int maxTotal;
  private final List<CidrBlock> trustedProxyBlocks;
  private final AtomicInteger activeTotal = new AtomicInteger();
  private final ConcurrentHashMap<String, AtomicInteger> activeByIp = new ConcurrentHashMap<>();

  public SseConnectionLimiter(RealtimeProperties properties) {
    this.maxPerIp = properties.maxSseConnectionsPerIp();
    this.maxTotal = properties.maxSseConnectionsTotal();
    this.trustedProxyBlocks =
        properties.trustedProxyCidrs().stream().map(String::trim).map(CidrBlock::parse).toList();
  }

  public boolean tryAcquire(String clientIp) {
    while (true) {
      int total = activeTotal.get();
      if (total >= maxTotal) {
        return false;
      }
      if (activeTotal.compareAndSet(total, total + 1)) {
        break;
      }
    }
    AtomicBoolean acquired = new AtomicBoolean(false);
    activeByIp.compute(
        clientIp,
        (ip, counter) -> {
          if (counter == null) {
            acquired.set(true);
            return new AtomicInteger(1);
          }
          if (counter.get() >= maxPerIp) {
            return counter;
          }
          counter.incrementAndGet();
          acquired.set(true);
          return counter;
        });
    if (!acquired.get()) {
      activeTotal.decrementAndGet();
      return false;
    }
    return true;
  }

  public void release(String clientIp) {
    activeTotal.updateAndGet(v -> Math.max(0, v - 1));
    activeByIp.computeIfPresent(
        clientIp,
        (ip, counter) -> {
          int remaining = counter.decrementAndGet();
          return remaining <= 0 ? null : counter;
        });
  }

  public String resolveClientIp(ServerHttpRequest request) {
    InetSocketAddress remote = request.getRemoteAddress();
    String peerIp =
        remote == null || remote.getAddress() == null
            ? "unknown"
            : remote.getAddress().getHostAddress();
    if (!"unknown".equals(peerIp) && isTrustedProxy(peerIp)) {
      String forwarded = request.getHeaders().getFirst("X-Forwarded-For");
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
