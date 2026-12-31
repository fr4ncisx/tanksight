package ar.gob.santotome.tanksight.telemetry.infrastructure.config;

import ar.gob.santotome.tanksight.telemetry.application.port.TelemetryUseCase;
import ar.gob.santotome.tanksight.telemetry.application.usecase.TelemetryApplicationService;
import ar.gob.santotome.tanksight.telemetry.domain.port.TankConfigPort;
import ar.gob.santotome.tanksight.telemetry.domain.port.TelemetryOutboxPort;
import ar.gob.santotome.tanksight.telemetry.domain.port.TelemetryRepositoryPort;
import java.time.Clock;
import java.time.Duration;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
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
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestClient;

@Configuration
@EnableScheduling
@EnableConfigurationProperties(TelemetryProperties.class)
@LoadBalancerClients({@LoadBalancerClient(name = "network-service")})
@RegisterReflectionForBinding({
  TelemetryProperties.class,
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
public class TelemetryWiringConfig {

  @Bean
  public Clock systemClock() {
    return Clock.systemUTC();
  }

  @Bean
  @LoadBalanced
  public RestClient.Builder loadBalancedRestClientBuilder(TelemetryProperties properties) {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofMillis(properties.clientTimeoutMs()));
    factory.setReadTimeout(Duration.ofMillis(properties.clientTimeoutMs()));
    return RestClient.builder()
        .requestFactory(factory)
        .defaultHeader(InternalTokenAuthFilter.HEADER_NAME, properties.internalServiceToken());
  }

  @Bean
  public NewTopic telemetrySampledTopic(TelemetryProperties properties) {
    return TopicBuilder.name(properties.telemetrySampledTopic())
        .partitions(3)
        .replicas(1)
        .build();
  }

  @Bean
  public NewTopic telemetrySampledDltTopic(TelemetryProperties properties) {
    return TopicBuilder.name(properties.telemetrySampledTopic() + ".DLT")
        .partitions(1)
        .replicas(1)
        .build();
  }

  @Bean
  public TelemetryUseCase telemetryUseCase(
      TelemetryRepositoryPort telemetryRepository,
      TankConfigPort tankConfigPort,
      TelemetryOutboxPort outboxPort,
      Clock clock,
      TelemetryProperties properties) {
    return new TelemetryApplicationService(
        telemetryRepository, tankConfigPort, outboxPort, clock, properties.maxPageSize());
  }
}
