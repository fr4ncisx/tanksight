package ar.gob.santotome.tanksight.alerting.infrastructure.config;

import ar.gob.santotome.tanksight.alerting.application.port.AlertingUseCase;
import ar.gob.santotome.tanksight.alerting.application.usecase.AlertingApplicationService;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.AlertOutboxPort;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.AlertRepositoryPort;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.NetworkMetadataPort;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.RuleStateRepositoryPort;
import java.time.Clock;
import java.time.Duration;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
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
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.util.backoff.FixedBackOff;
import org.springframework.web.client.RestClient;

@Configuration
@EnableScheduling
@EnableConfigurationProperties(AlertingProperties.class)
@LoadBalancerClients({@LoadBalancerClient(name = "network-service")})
@RegisterReflectionForBinding({
  AlertingProperties.class,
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
public class AlertingWiringConfig {

  @Bean
  public Clock systemClock() {
    return Clock.systemUTC();
  }

  @Bean
  @LoadBalanced
  public RestClient.Builder loadBalancedRestClientBuilder(AlertingProperties properties) {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofMillis(properties.clientTimeoutMs()));
    factory.setReadTimeout(Duration.ofMillis(properties.clientTimeoutMs()));
    return RestClient.builder()
        .requestFactory(factory)
        .defaultHeader(InternalTokenAuthFilter.HEADER_NAME, properties.internalServiceToken());
  }

  @Bean
  public NewTopic alertChangedTopic(AlertingProperties properties) {
    return TopicBuilder.name(properties.alertChangedTopic()).partitions(3).replicas(1).build();
  }

  @Bean
  public NewTopic alertChangedDltTopic(AlertingProperties properties) {
    return TopicBuilder.name(properties.alertChangedTopic() + ".DLT")
        .partitions(1)
        .replicas(1)
        .build();
  }

  @Bean
  public NewTopic complaintChangedTopic(AlertingProperties properties) {
    return TopicBuilder.name(properties.complaintChangedTopic()).partitions(3).replicas(1).build();
  }

  @Bean
  public NewTopic complaintChangedDltTopic(AlertingProperties properties) {
    return TopicBuilder.name(properties.complaintChangedTopic() + ".DLT")
        .partitions(1)
        .replicas(1)
        .build();
  }

  @Bean
  public CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate) {
    DeadLetterPublishingRecoverer recoverer =
        new DeadLetterPublishingRecoverer(
            kafkaTemplate, (record, ex) -> new TopicPartition(record.topic() + ".DLT", 0));
    return new DefaultErrorHandler(recoverer, new FixedBackOff(200L, 2L));
  }

  @Bean
  public AlertingUseCase alertingUseCase(
      AlertRepositoryPort alertRepository,
      RuleStateRepositoryPort ruleStateRepository,
      NetworkMetadataPort networkMetadata,
      AlertOutboxPort outboxPort,
      Clock clock,
      AlertingProperties properties) {
    return new AlertingApplicationService(
        alertRepository,
        ruleStateRepository,
        networkMetadata,
        outboxPort,
        clock,
        properties.maxPageSize());
  }
}
