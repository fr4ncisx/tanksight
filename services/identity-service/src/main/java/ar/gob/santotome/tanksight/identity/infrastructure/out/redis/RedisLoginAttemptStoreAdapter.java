package ar.gob.santotome.tanksight.identity.infrastructure.out.redis;

import ar.gob.santotome.tanksight.identity.domain.port.LoginAttemptStorePort;
import ar.gob.santotome.tanksight.identity.domain.service.IdentityPolicy;
import ar.gob.santotome.tanksight.identity.infrastructure.config.IdentityProperties;
import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RedisLoginAttemptStoreAdapter implements LoginAttemptStorePort {

  private static final String FAIL_PREFIX = "tanksight:login:fail:";

  private final StringRedisTemplate redisTemplate;
  private final IdentityPolicy policy;
  private final int maxAttempts;
  private final Duration window;

  public RedisLoginAttemptStoreAdapter(
      StringRedisTemplate redisTemplate, IdentityPolicy policy, IdentityProperties properties) {
    this.redisTemplate = redisTemplate;
    this.policy = policy;
    this.maxAttempts = properties.lockout().maxAttempts();
    this.window = Duration.ofSeconds(properties.lockout().windowSeconds());
  }

  @Override
  public boolean isLocked(String identifierKey) {
    String raw = redisTemplate.opsForValue().get(redisKey(identifierKey));
    if (raw == null || raw.isBlank()) {
      return false;
    }
    try {
      return Long.parseLong(raw) >= maxAttempts;
    } catch (NumberFormatException ex) {
      return false;
    }
  }

  @Override
  public void recordFailure(String identifierKey) {
    String key = redisKey(identifierKey);
    Long count = redisTemplate.opsForValue().increment(key);
    if (count != null && count == 1L) {
      redisTemplate.expire(key, window);
    }
  }

  @Override
  public void clearFailures(String identifierKey) {
    redisTemplate.delete(redisKey(identifierKey));
  }

  private String redisKey(String identifierKey) {
    return FAIL_PREFIX + policy.sha256Hex(identifierKey);
  }
}
