package ar.gob.santotome.tanksight.realtime.infrastructure.out.cache;

import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicOverviewView;
import ar.gob.santotome.tanksight.realtime.domain.port.RealtimePorts.SnapshotStorePort;
import ar.gob.santotome.tanksight.realtime.infrastructure.config.RealtimeProperties;
import java.time.Duration;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

@Component
public class RedisSnapshotStoreAdapter implements SnapshotStorePort {

  private static final String PUBLIC_OVERVIEW_KEY = "tanksight:realtime:public-overview";

  private final ReactiveStringRedisTemplate redisTemplate;
  private final JsonMapper jsonMapper;
  private final Duration ttl;

  public RedisSnapshotStoreAdapter(
      ReactiveStringRedisTemplate redisTemplate,
      JsonMapper jsonMapper,
      RealtimeProperties properties) {
    this.redisTemplate = redisTemplate;
    this.jsonMapper = jsonMapper;
    this.ttl = Duration.ofSeconds(properties.snapshotTtlSeconds());
  }

  @Override
  public Mono<Void> savePublicOverview(PublicOverviewView overview) {
    String json = jsonMapper.writeValueAsString(overview);
    return redisTemplate.opsForValue().set(PUBLIC_OVERVIEW_KEY, json, ttl).then();
  }

  @Override
  public Mono<PublicOverviewView> getPublicOverview() {
    return redisTemplate
        .opsForValue()
        .get(PUBLIC_OVERVIEW_KEY)
        .map(json -> jsonMapper.readValue(json, PublicOverviewView.class));
  }
}
