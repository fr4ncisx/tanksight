package ar.gob.santotome.tanksight.identity.infrastructure.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ar.gob.santotome.tanksight.identity.domain.model.RefreshFamily;
import ar.gob.santotome.tanksight.identity.domain.service.IdentityPolicy;
import ar.gob.santotome.tanksight.identity.infrastructure.config.IdentityProperties;
import ar.gob.santotome.tanksight.identity.infrastructure.out.redis.RedisLoginAttemptStoreAdapter;
import ar.gob.santotome.tanksight.identity.infrastructure.out.redis.RedisRefreshTokenStoreAdapter;
import ar.gob.santotome.tanksight.identity.infrastructure.out.security.NimbusJwtTokenIssuerAdapter;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class IdentitySecurityAdaptersTest {

  private static final Instant NOW = Instant.parse("2026-12-25T12:00:00Z");

  @Test
  @SuppressWarnings("unchecked")
  void redisRefreshStoreHandlesExpiredBlankMalformedAndDenylistBranches() {
    StringRedisTemplate redis = mock(StringRedisTemplate.class);
    ValueOperations<String, String> ops = mock(ValueOperations.class);
    when(redis.opsForValue()).thenReturn(ops);
    RedisRefreshTokenStoreAdapter store =
        new RedisRefreshTokenStoreAdapter(redis, Clock.fixed(NOW, ZoneOffset.UTC));

    store.saveFamily(new RefreshFamily("f0", UUID.randomUUID(), "t0", true, NOW));
    store.saveFamily(new RefreshFamily("f1", UUID.randomUUID(), "t1", true, NOW.minusSeconds(10)));
    store.addAccessToDenylist("j0", NOW);
    store.addAccessToDenylist("j1", NOW.minusSeconds(5));
    verify(ops, never()).set(anyString(), anyString(), any(Duration.class));

    when(ops.get("tanksight:jwt:family:blank")).thenReturn("   ");
    when(ops.get("tanksight:jwt:family:corrupt")).thenReturn("a|b");
    when(ops.get("tanksight:jwt:family:missing")).thenReturn(null);
    assertThat(store.findFamily("blank")).isEmpty();
    assertThat(store.findFamily("corrupt")).isEmpty();
    assertThat(store.findFamily("missing")).isEmpty();

    when(redis.hasKey("tanksight:jwt:denylist:j-no")).thenReturn(false);
    when(redis.hasKey("tanksight:jwt:denylist:j-yes")).thenReturn(true);
    assertThat(store.isAccessRevoked("j-no")).isFalse();
    assertThat(store.isAccessRevoked("j-yes")).isTrue();
  }

  @Test
  @SuppressWarnings("unchecked")
  void redisLoginAttemptStoreTracksLockoutThresholdExpiryAndClear() {
    StringRedisTemplate redis = mock(StringRedisTemplate.class);
    ValueOperations<String, String> ops = mock(ValueOperations.class);
    when(redis.opsForValue()).thenReturn(ops);
    IdentityPolicy policy = new IdentityPolicy();
    IdentityProperties props =
        new IdentityProperties(
            true,
            "Strict",
            "TS_ACCESS",
            "TS_REFRESH",
            "XSRF-TOKEN",
            "https://tanksight.localhost",
            "tanksight-api",
            900,
            604800,
            "k1",
            "/tmp/priv.pem",
            "/tmp/pub.pem",
            600,
            100,
            "/tmp/seed.json",
            "test-internal-service-token-at-least-32-bytes",
            new IdentityProperties.Toggle(true),
            new IdentityProperties.Toggle(true),
            new IdentityProperties.Argon2Config(16, 32, 1, 16384, 2),
            new IdentityProperties.LockoutConfig(3, 300));
    RedisLoginAttemptStoreAdapter adapter = new RedisLoginAttemptStoreAdapter(redis, policy, props);
    String expectedKey = "tanksight:login:fail:" + policy.sha256Hex("user@example.com");

    when(ops.get(expectedKey)).thenReturn(null, "  ", "bad-num", "2", "3");
    assertThat(adapter.isLocked("user@example.com")).isFalse();
    assertThat(adapter.isLocked("user@example.com")).isFalse();
    assertThat(adapter.isLocked("user@example.com")).isFalse();
    assertThat(adapter.isLocked("user@example.com")).isFalse();
    assertThat(adapter.isLocked("user@example.com")).isTrue();

    when(ops.increment(expectedKey)).thenReturn(1L, 2L, null);
    adapter.recordFailure("user@example.com");
    adapter.recordFailure("user@example.com");
    adapter.recordFailure("user@example.com");
    verify(redis).expire(expectedKey, Duration.ofSeconds(300));

    adapter.clearFailures("user@example.com");
    verify(redis).delete(expectedKey);
  }

  @Test
  void throwsClearExceptionWhenKeyFilesAreMissing(@TempDir Path dir) {
    assertThatThrownBy(() -> NimbusJwtTokenIssuerAdapter.loadPublicKey(dir.resolve("missing.pem")))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> NimbusJwtTokenIssuerAdapter.loadPrivateKey(dir.resolve("missing.pem")))
        .isInstanceOf(IllegalStateException.class);
  }
}
