package ar.gob.santotome.tanksight.gateway.config;

import java.util.Locale;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

@Component
public class GatewayProductionGuard implements InitializingBean {

  private final Environment environment;
  private final GatewayProperties properties;

  public GatewayProductionGuard(Environment environment, GatewayProperties properties) {
    this.environment = environment;
    this.properties = properties;
  }

  @Override
  public void afterPropertiesSet() {
    if (!environment.acceptsProfiles(Profiles.of("prod"))) {
      return;
    }
    if (isLoopbackHost(properties.jwtIssuer())) {
      throw new IllegalStateException("JWT_ISSUER must not target localhost in prod profile");
    }
    for (String origin : properties.corsAllowedOrigins()) {
      if (isLoopbackHost(origin)) {
        throw new IllegalStateException(
            "CORS_ALLOWED_ORIGINS must not contain localhost in prod profile");
      }
    }
  }

  private static boolean isLoopbackHost(String value) {
    if (value == null) {
      return false;
    }
    String lower = value.toLowerCase(Locale.ROOT);
    return lower.contains("localhost") || lower.contains("127.0.0.1");
  }
}
