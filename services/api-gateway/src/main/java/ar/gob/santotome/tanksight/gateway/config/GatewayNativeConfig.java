package ar.gob.santotome.tanksight.gateway.config;

import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.cloud.consul.model.http.agent.NewService;
import org.springframework.cloud.consul.model.http.agent.Service;
import org.springframework.cloud.consul.model.http.catalog.CatalogService;
import org.springframework.cloud.consul.model.http.catalog.Node;
import org.springframework.cloud.consul.model.http.health.Check;
import org.springframework.cloud.consul.model.http.health.HealthService;
import org.springframework.cloud.consul.model.http.kv.GetValue;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClients;
import org.springframework.context.annotation.Configuration;

@Configuration
@LoadBalancerClients({
  @LoadBalancerClient(name = "identity-service"),
  @LoadBalancerClient(name = "network-service"),
  @LoadBalancerClient(name = "telemetry-service"),
  @LoadBalancerClient(name = "alerting-service"),
  @LoadBalancerClient(name = "complaints-service"),
  @LoadBalancerClient(name = "realtime-service"),
  @LoadBalancerClient(name = "simulator-service")
})
@RegisterReflectionForBinding({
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
public class GatewayNativeConfig {}
