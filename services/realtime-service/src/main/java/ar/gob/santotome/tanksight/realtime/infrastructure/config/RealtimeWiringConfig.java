package ar.gob.santotome.tanksight.realtime.infrastructure.config;

import ar.gob.santotome.tanksight.realtime.application.port.RealtimeHubUseCase;
import ar.gob.santotome.tanksight.realtime.application.usecase.RealtimeHubApplicationService;
import ar.gob.santotome.tanksight.realtime.domain.port.RealtimePorts.BootstrapClientPort;
import ar.gob.santotome.tanksight.realtime.domain.port.RealtimePorts.SnapshotStorePort;
import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.cloud.consul.model.http.agent.NewService;
import org.springframework.cloud.consul.model.http.agent.Service;
import org.springframework.cloud.consul.model.http.catalog.CatalogService;
import org.springframework.cloud.consul.model.http.catalog.Node;
import org.springframework.cloud.consul.model.http.health.Check;
import org.springframework.cloud.consul.model.http.health.HealthService;
import org.springframework.cloud.consul.model.http.kv.GetValue;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

@Configuration
@EnableConfigurationProperties(RealtimeProperties.class)
@LoadBalancerClients({
  @LoadBalancerClient(name = "network-service"),
  @LoadBalancerClient(name = "telemetry-service"),
  @LoadBalancerClient(name = "alerting-service")
})
@RegisterReflectionForBinding({
  RealtimeProperties.class,
  NewService.class,
  NewService.Check.class,
  Service.class,
  CatalogService.class,
  Node.class,
  Check.class,
  Check.CheckStatus.class,
  HealthService.class,
  HealthService.Node.class,
  HealthService.Service.class,
  GetValue.class
})
public class RealtimeWiringConfig {

  @Bean
  public Clock systemClock() {
    return Clock.systemUTC();
  }

  @Bean
  @LoadBalanced
  public WebClient.Builder loadBalancedWebClientBuilder(RealtimeProperties properties) {
    int timeoutMs = Math.toIntExact(properties.clientTimeoutMs());
    HttpClient httpClient =
        HttpClient.create()
            .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, timeoutMs)
            .responseTimeout(Duration.ofMillis(timeoutMs))
            .doOnConnected(
                conn ->
                    conn.addHandlerLast(new ReadTimeoutHandler(timeoutMs, TimeUnit.MILLISECONDS))
                        .addHandlerLast(new WriteTimeoutHandler(timeoutMs, TimeUnit.MILLISECONDS)));
    return WebClient.builder()
        .clientConnector(new ReactorClientHttpConnector(httpClient))
        .defaultHeader("X-Internal-Service-Token", properties.internalServiceToken());
  }

  @Bean
  public RealtimeHubUseCase realtimeHubUseCase(
      BootstrapClientPort bootstrapClient, SnapshotStorePort snapshotStore, Clock clock) {
    return new RealtimeHubApplicationService(bootstrapClient, snapshotStore, clock);
  }

  @Bean
  public ApplicationRunner bootstrapRunner(RealtimeHubUseCase hubUseCase) {
    return args -> hubUseCase.bootstrap().subscribe();
  }
}
