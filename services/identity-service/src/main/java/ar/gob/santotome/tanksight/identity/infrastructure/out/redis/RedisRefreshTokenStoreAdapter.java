package ar.gob.santotome.tanksight.identity.infrastructure.out.redis;

import ar.gob.santotome.tanksight.identity.domain.model.RefreshFamily;
import ar.gob.santotome.tanksight.identity.domain.port.RefreshTokenStorePort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RedisRefreshTokenStoreAdapter implements RefreshTokenStorePort {

  private static final String FAMILY_PREFIX = "tanksight:jwt:family:";
  private static final String DENYLIST_PREFIX = "tanksight:jwt:denylist:";

  private final StringRedisTemplate redisTemplate;
  private final Clock clock;

  public RedisRefreshTokenStoreAdapter(StringRedisTemplate redisTemplate, Clock clock) {
    this.redisTemplate = redisTemplate;
    this.clock = clock;
  }

  @Override
  public void saveFamily(RefreshFamily family) {
    Duration ttl = Duration.between(clock.instant(), family.expiresAt());
    if (ttl.isNegative() || ttl.isZero()) {
      return;
    }
    String serialized =
        family.userId()
            + "|"
            + family.currentTokenId()
            + "|"
            + family.active()
            + "|"
            + family.expiresAt().getEpochSecond();
    redisTemplate.opsForValue().set(FAMILY_PREFIX + family.familyId(), serialized, ttl);
  }

  @Override
  public Optional<RefreshFamily> findFamily(String familyId) {
    String raw = redisTemplate.opsForValue().get(FAMILY_PREFIX + familyId);
    if (raw == null || raw.isBlank()) {
      return Optional.empty();
    }
    String[] parts = raw.split("\\|");
    if (parts.length != 4) {
      return Optional.empty();
    }
    return Optional.of(
        new RefreshFamily(
            familyId,
            UUID.fromString(parts[0]),
            parts[1],
            Boolean.parseBoolean(parts[2]),
            Instant.ofEpochSecond(Long.parseLong(parts[3]))));
  }

  @Override
  public void revokeFamily(String familyId) {
    findFamily(familyId)
        .ifPresent(
            family ->
                saveFamily(
                    new RefreshFamily(
                        family.familyId(),
                        family.userId(),
                        family.currentTokenId(),
                        false,
                        family.expiresAt())));
  }

  @Override
  public void addAccessToDenylist(String accessJti, Instant expiresAt) {
    Duration ttl = Duration.between(clock.instant(), expiresAt);
    if (!ttl.isNegative() && !ttl.isZero()) {
      redisTemplate.opsForValue().set(DENYLIST_PREFIX + accessJti, "revoked", ttl);
    }
  }

  @Override
  public boolean isAccessRevoked(String accessJti) {
    return Boolean.TRUE.equals(redisTemplate.hasKey(DENYLIST_PREFIX + accessJti));
  }
}
