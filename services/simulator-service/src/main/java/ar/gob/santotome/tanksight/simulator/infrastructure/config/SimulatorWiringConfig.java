package ar.gob.santotome.tanksight.simulator.infrastructure.config;

import ar.gob.santotome.tanksight.simulator.application.port.ScenarioControlUseCase;
import ar.gob.santotome.tanksight.simulator.application.usecase.SimulatorApplicationService;
import ar.gob.santotome.tanksight.simulator.domain.port.TankCatalogClientPort;
import ar.gob.santotome.tanksight.simulator.domain.port.TelemetryClientPort;
import ar.gob.santotome.tanksight.simulator.domain.service.SimulationEngine;
import java.time.Clock;
import java.time.Duration;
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
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestClient;

@Configuration
@EnableScheduling
@EnableConfigurationProperties(SimulatorProperties.class)
@LoadBalancerClients({
  @LoadBalancerClient(name = "network-service"),
  @LoadBalancerClient(name = "telemetry-service")
})
@RegisterReflectionForBinding({
  SimulatorProperties.class,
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
public class SimulatorWiringConfig {

  @Bean
  public Clock systemClock() {
    return Clock.systemUTC();
  }

  @Bean
  @LoadBalanced
  public RestClient.Builder loadBalancedRestClientBuilder(SimulatorProperties properties) {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofMillis(properties.clientTimeoutMs()));
    factory.setReadTimeout(Duration.ofMillis(properties.clientTimeoutMs()));
    return RestClient.builder()
        .requestFactory(factory)
        .defaultHeader("X-Internal-Service-Token", properties.internalServiceToken());
  }

  @Bean
  public SimulationEngine simulationEngine(SimulatorProperties properties) {
    return new SimulationEngine(properties.tickMs());
  }

  @Bean
  public ScenarioControlUseCase scenarioControlUseCase(
      SimulationEngine engine,
      TankCatalogClientPort tankCatalogClient,
      TelemetryClientPort telemetryClient,
      Clock clock) {
    return new SimulatorApplicationService(engine, tankCatalogClient, telemetryClient, clock);
  }
}
