package ar.gob.santotome.tanksight.network.infrastructure.config;

import ar.gob.santotome.tanksight.network.application.port.NetworkCatalogUseCase;
import ar.gob.santotome.tanksight.network.application.usecase.AlertRuleCatalogService;
import ar.gob.santotome.tanksight.network.application.usecase.NetworkCatalogApplicationService;
import ar.gob.santotome.tanksight.network.application.usecase.ScheduledCutCatalogService;
import ar.gob.santotome.tanksight.network.application.usecase.SupplySourceCatalogService;
import ar.gob.santotome.tanksight.network.application.usecase.TankCatalogService;
import ar.gob.santotome.tanksight.network.application.usecase.ZoneCatalogService;
import ar.gob.santotome.tanksight.network.domain.port.AlertRuleRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.OutboxRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.ScheduledCutRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.SupplySourceRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.TankRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.ZoneRepositoryPort;
import java.time.Clock;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.consul.model.http.agent.NewService;
import org.springframework.cloud.consul.model.http.agent.Service;
import org.springframework.cloud.consul.model.http.catalog.CatalogService;
import org.springframework.cloud.consul.model.http.catalog.Node;
import org.springframework.cloud.consul.model.http.health.Check;
import org.springframework.cloud.consul.model.http.health.HealthService;
import org.springframework.cloud.consul.model.http.kv.GetValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties(NetworkProperties.class)
@RegisterReflectionForBinding({
  NetworkProperties.class,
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
public class NetworkWiringConfig {

  @Bean
  public Clock systemClock() {
    return Clock.systemUTC();
  }

  @Bean
  public NewTopic networkChangedTopic(NetworkProperties properties) {
    return TopicBuilder.name(properties.networkChangedTopic())
        .partitions(3)
        .replicas(1)
        .build();
  }

  @Bean
  public NewTopic networkChangedDltTopic(NetworkProperties properties) {
    return TopicBuilder.name(properties.networkChangedTopic() + ".DLT")
        .partitions(1)
        .replicas(1)
        .build();
  }

  @Bean
  public NetworkCatalogUseCase networkCatalogUseCase(
      SupplySourceRepositoryPort supplySourceRepository,
      TankRepositoryPort tankRepository,
      ZoneRepositoryPort zoneRepository,
      AlertRuleRepositoryPort alertRuleRepository,
      ScheduledCutRepositoryPort scheduledCutRepository,
      OutboxRepositoryPort outboxRepository,
      Clock clock,
      NetworkProperties properties) {
    int maxPageSize = properties.maxPageSize();
    return new NetworkCatalogApplicationService(
        new SupplySourceCatalogService(supplySourceRepository, outboxRepository, clock, maxPageSize),
        new TankCatalogService(
            supplySourceRepository, tankRepository, outboxRepository, clock, maxPageSize),
        new ZoneCatalogService(tankRepository, zoneRepository, outboxRepository, clock, maxPageSize),
        new AlertRuleCatalogService(
            tankRepository, alertRuleRepository, outboxRepository, clock, maxPageSize),
        new ScheduledCutCatalogService(
            zoneRepository, scheduledCutRepository, outboxRepository, clock, maxPageSize));
  }
}
