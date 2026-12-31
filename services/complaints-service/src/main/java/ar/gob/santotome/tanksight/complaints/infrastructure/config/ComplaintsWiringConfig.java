package ar.gob.santotome.tanksight.complaints.infrastructure.config;

import ar.gob.santotome.tanksight.complaints.application.port.ComplaintsUseCase;
import ar.gob.santotome.tanksight.complaints.application.usecase.ComplaintsApplicationService;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.AssignmentRepositoryPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.CategoryRepositoryPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.ComplaintRepositoryPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.ComplaintsOutboxPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.CustomerProfileClientPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.ZoneLookupClientPort;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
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
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableScheduling
@EnableConfigurationProperties(ComplaintsProperties.class)
@LoadBalancerClients({
  @LoadBalancerClient(name = "identity-service"),
  @LoadBalancerClient(name = "network-service")
})
@RegisterReflectionForBinding({
  ComplaintsProperties.class,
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
public class ComplaintsWiringConfig {

  @Bean
  public Clock systemClock() {
    return Clock.systemUTC();
  }

  @Bean
  @LoadBalanced
  public RestClient.Builder loadBalancedRestClientBuilder(ComplaintsProperties properties) {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofMillis(properties.clientTimeoutMs()));
    factory.setReadTimeout(Duration.ofMillis(properties.clientTimeoutMs()));
    return RestClient.builder()
        .requestFactory(factory)
        .defaultHeader("X-Internal-Service-Token", properties.internalServiceToken());
  }

  @Bean
  public ComplaintsUseCase complaintsUseCase(
      CategoryRepositoryPort categoryRepository,
      ComplaintRepositoryPort complaintRepository,
      AssignmentRepositoryPort assignmentRepository,
      CustomerProfileClientPort customerProfileClient,
      ZoneLookupClientPort zoneLookupClient,
      ComplaintsOutboxPort outboxPort,
      Clock clock,
      ComplaintsProperties properties) {
    return new ComplaintsApplicationService(
        categoryRepository,
        complaintRepository,
        assignmentRepository,
        customerProfileClient,
        zoneLookupClient,
        outboxPort,
        clock,
        properties.maxPageSize());
  }

  @Bean
  public ApplicationRunner categorySeedRunner(
      ComplaintsProperties properties,
      CategoryRepositoryPort categoryRepository,
      ComplaintsUseCase complaintsUseCase,
      JsonMapper jsonMapper) {
    return args -> {
      if (!properties.seedEnabled() || categoryRepository.count() > 0) {
        return;
      }
      Path path = Path.of(properties.seedPath());
      if (!Files.exists(path)) {
        return;
      }
      JsonNode root = jsonMapper.readTree(Files.readString(path));
      for (JsonNode n : root.path("categories")) {
        complaintsUseCase.createCategory(
            n.get("code").asText(),
            n.get("name").asText(),
            n.get("description").asText(),
            n.path("active").asBoolean(true));
      }
    };
  }
}
