package ar.gob.santotome.tanksight.gateway.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class GatewayProductionGuardTest {

  private static GatewayProperties props(String issuer, List<String> origins) {
    return new GatewayProperties(
        "TS_ACCESS",
        "XSRF-TOKEN",
        "/tmp/public.pem",
        issuer,
        "tanksight-api",
        origins,
        30,
        60,
        120,
        60,
        300,
        60,
        20,
        60,
        180,
        60,
        300,
        60,
        180,
        60,
        180,
        60,
        5,
        30,
        2,
        List.of("172.28.0.0/24"));
  }

  @Test
  void allowsLoopbackInLocalProfileAndValidDomainInProdProfile() {
    MockEnvironment local = new MockEnvironment().withProperty("spring.profiles.active", "local");
    local.setActiveProfiles("local");
    assertThatCode(
            () ->
                new GatewayProductionGuard(
                        local, props("https://tanksight.localhost", List.of("https://localhost")))
                    .afterPropertiesSet())
        .doesNotThrowAnyException();

    MockEnvironment prod = new MockEnvironment();
    prod.setActiveProfiles("prod");
    assertThatCode(
            () ->
                new GatewayProductionGuard(
                        prod,
                        props("https://demo.tanksight.ar", List.of("https://demo.tanksight.ar")))
                    .afterPropertiesSet())
        .doesNotThrowAnyException();
  }

  @Test
  void rejectsLoopbackIssuerOrCorsOriginInProdProfile() {
    MockEnvironment prod = new MockEnvironment();
    prod.setActiveProfiles("prod");

    assertThatThrownBy(
            () ->
                new GatewayProductionGuard(
                        prod,
                        props(
                            "https://tanksight.localhost", List.of("https://demo.tanksight.ar")))
                    .afterPropertiesSet())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("JWT_ISSUER");

    assertThatThrownBy(
            () ->
                new GatewayProductionGuard(
                        prod,
                        props("https://demo.tanksight.ar", List.of("https://127.0.0.1")))
                    .afterPropertiesSet())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("CORS_ALLOWED_ORIGINS");
  }
}
