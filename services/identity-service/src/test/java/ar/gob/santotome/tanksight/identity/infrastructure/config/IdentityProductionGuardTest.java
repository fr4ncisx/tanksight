package ar.gob.santotome.tanksight.identity.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class IdentityProductionGuardTest {

  private static IdentityProperties props(
      boolean cookieSecure, String issuer, String internalToken, boolean demoSeed) {
    return new IdentityProperties(
        cookieSecure,
        "Strict",
        "TS_ACCESS",
        "TS_REFRESH",
        "XSRF-TOKEN",
        issuer,
        "tanksight-api",
        900,
        604800,
        "prod-key-1",
        "/etc/tanksight/certs/jwt-private.pem",
        "/etc/tanksight/certs/jwt-public.pem",
        600,
        100,
        "/etc/tanksight/seeds/identity-mock.seed.json",
        internalToken,
        new IdentityProperties.Toggle(true),
        new IdentityProperties.Toggle(demoSeed),
        new IdentityProperties.Argon2Config(16, 32, 1, 16384, 2),
        new IdentityProperties.LockoutConfig(10, 300));
  }

  @Test
  void skipsChecksOutsideProdAndPassesValidProdConfig() {
    MockEnvironment local = new MockEnvironment();
    local.setActiveProfiles("local");
    assertThatCode(
            () ->
                new IdentityProductionGuard(
                        local,
                        props(
                            false,
                            "https://tanksight.localhost",
                            "change_me_local_internal_token_at_least_32_chars",
                            true))
                    .afterPropertiesSet())
        .doesNotThrowAnyException();

    MockEnvironment prod = new MockEnvironment();
    prod.setActiveProfiles("prod");
    prod.setProperty("DEMO_ADMIN_PASSWORD", "ProdAdminStrong2026!#");
    prod.setProperty("DEMO_OPERATOR_PASSWORD", "ProdOperStrong2026!#");
    prod.setProperty("DEMO_CREW_PASSWORD", "ProdCrewStrong2026!#");
    prod.setProperty("DEMO_CITIZEN_PASSWORD", "ProdCitizenStrong2026!#");
    assertThatCode(
            () ->
                new IdentityProductionGuard(
                        prod,
                        props(
                            true,
                            "https://demo.tanksight.ar",
                            "9f8e7d6c5b4a32109f8e7d6c5b4a3210",
                            true))
                    .afterPropertiesSet())
        .doesNotThrowAnyException();
  }

  @Test
  void rejectsPlaceholderSecretsAndLoopbackIssuerInProd() {
    MockEnvironment prod = new MockEnvironment();
    prod.setActiveProfiles("prod");
    prod.setProperty("DEMO_ADMIN_PASSWORD", "change_me_demo_admin");
    prod.setProperty("DEMO_OPERATOR_PASSWORD", "ProdOperStrong2026!#");
    prod.setProperty("DEMO_CREW_PASSWORD", "ProdCrewStrong2026!#");
    prod.setProperty("DEMO_CITIZEN_PASSWORD", "ProdCitizenStrong2026!#");

    assertThatThrownBy(
            () ->
                new IdentityProductionGuard(
                        prod,
                        props(
                            true,
                            "https://demo.tanksight.ar",
                            "9f8e7d6c5b4a32109f8e7d6c5b4a3210",
                            true))
                    .afterPropertiesSet())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("DEMO_ADMIN_PASSWORD");

    assertThatThrownBy(
            () ->
                new IdentityProductionGuard(
                        prod,
                        props(
                            true,
                            "https://tanksight.localhost",
                            "9f8e7d6c5b4a32109f8e7d6c5b4a3210",
                            false))
                    .afterPropertiesSet())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("JWT_ISSUER");

    assertThatThrownBy(
            () ->
                new IdentityProductionGuard(
                        prod,
                        props(
                            true,
                            "https://demo.tanksight.ar",
                            "change_me_local_internal_token_at_least_32_chars",
                            false))
                    .afterPropertiesSet())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("INTERNAL_SERVICE_TOKEN");

    assertThatThrownBy(
            () ->
                new IdentityProductionGuard(
                        prod,
                        props(
                            false,
                            "https://demo.tanksight.ar",
                            "9f8e7d6c5b4a32109f8e7d6c5b4a3210",
                            false))
                    .afterPropertiesSet())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("COOKIE_SECURE");

    assertThatThrownBy(
            () ->
                new IdentityProductionGuard(
                        prod,
                        props(
                            true,
                            "https://127.0.0.1",
                            "9f8e7d6c5b4a32109f8e7d6c5b4a3210",
                            false))
                    .afterPropertiesSet())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("JWT_ISSUER");

    MockEnvironment shortPwdProd = new MockEnvironment();
    shortPwdProd.setActiveProfiles("prod");
    shortPwdProd.setProperty("DEMO_ADMIN_PASSWORD", "short");
    assertThatThrownBy(
            () ->
                new IdentityProductionGuard(
                        shortPwdProd,
                        props(
                            true,
                            "https://demo.tanksight.ar",
                            "9f8e7d6c5b4a32109f8e7d6c5b4a3210",
                            true))
                    .afterPropertiesSet())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("DEMO_ADMIN_PASSWORD");

    MockEnvironment missingPwdProd = new MockEnvironment();
    missingPwdProd.setActiveProfiles("prod");
    assertThatThrownBy(
            () ->
                new IdentityProductionGuard(
                        missingPwdProd,
                        props(
                            true,
                            "https://demo.tanksight.ar",
                            "9f8e7d6c5b4a32109f8e7d6c5b4a3210",
                            true))
                    .afterPropertiesSet())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("DEMO_ADMIN_PASSWORD");
  }
}
