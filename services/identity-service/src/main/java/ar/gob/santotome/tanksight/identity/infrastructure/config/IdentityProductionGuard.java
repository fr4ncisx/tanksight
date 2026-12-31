package ar.gob.santotome.tanksight.identity.infrastructure.config;

import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

@Component
public class IdentityProductionGuard implements InitializingBean {

  private static final List<String> DEMO_PASSWORD_KEYS =
      List.of(
          "DEMO_ADMIN_PASSWORD",
          "DEMO_OPERATOR_PASSWORD",
          "DEMO_CREW_PASSWORD",
          "DEMO_CITIZEN_PASSWORD");

  private final Environment environment;
  private final IdentityProperties properties;

  public IdentityProductionGuard(Environment environment, IdentityProperties properties) {
    this.environment = environment;
    this.properties = properties;
  }

  @Override
  public void afterPropertiesSet() {
    if (!environment.acceptsProfiles(Profiles.of("prod"))) {
      return;
    }
    if (!properties.cookieSecure()) {
      throw new IllegalStateException("COOKIE_SECURE must be true in prod profile");
    }
    String issuer = properties.jwtIssuer().toLowerCase(Locale.ROOT);
    if (issuer.contains("localhost") || issuer.contains("127.0.0.1")) {
      throw new IllegalStateException("JWT_ISSUER must not target localhost in prod profile");
    }
    if (isPlaceholder(properties.internalServiceToken())) {
      throw new IllegalStateException("INTERNAL_SERVICE_TOKEN must not use a placeholder in prod");
    }
    if (properties.demoSeed().enabled()) {
      for (String key : DEMO_PASSWORD_KEYS) {
        String value = environment.getProperty(key);
        if (value == null || value.length() < 12 || isPlaceholder(value)) {
          throw new IllegalStateException(
              key + " must be at least 12 characters and not a placeholder in prod profile");
        }
      }
    }
  }

  private static boolean isPlaceholder(String value) {
    return value != null && value.toLowerCase(Locale.ROOT).startsWith("change_me_");
  }
}
