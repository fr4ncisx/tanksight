package ar.gob.santotome.tanksight.simulator.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ar.gob.santotome.tanksight.simulator.application.port.ScenarioControlUseCase;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulationScenario;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulatorState;
import ar.gob.santotome.tanksight.simulator.infrastructure.in.rest.AdminSimulatorController;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.servlet.http.Cookie;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
    controllers = AdminSimulatorController.class,
    properties = {
      "CONSUL_HOST=127.0.0.1",
      "CONSUL_PORT=8500",
      "spring.cloud.consul.enabled=false",
      "spring.cloud.consul.config.enabled=false",
      "spring.cloud.consul.discovery.enabled=false"
    })
@Import(SimulatorSecurityConfig.class)
@EnableConfigurationProperties(SimulatorProperties.class)
class SimulatorSecurityIntegrationTest {

  private static final KeyPair KEY_PAIR = generateKeyPair();
  private static final Path PUBLIC_KEY_PATH = writePublicKey(KEY_PAIR);

  @Autowired private MockMvc mockMvc;
  @MockitoBean private ScenarioControlUseCase scenarioControl;

  @DynamicPropertySource
  static void registerProps(DynamicPropertyRegistry registry) {
    registry.add("tanksight.simulator.access-cookie-name", () -> "TS_ACCESS");
    registry.add("tanksight.simulator.csrf-cookie-name", () -> "XSRF-TOKEN");
    registry.add("tanksight.simulator.jwt-issuer", () -> "https://tanksight.localhost");
    registry.add("tanksight.simulator.jwt-audience", () -> "tanksight-api");
    registry.add("tanksight.simulator.jwt-public-key-path", PUBLIC_KEY_PATH::toString);
    registry.add("tanksight.simulator.network-service-base-url", () -> "http://network-service");
    registry.add("tanksight.simulator.telemetry-service-base-url", () -> "http://telemetry-service");
    registry.add("tanksight.simulator.tick-ms", () -> "5000");
    registry.add("tanksight.simulator.scheduler-enabled", () -> "false");
    registry.add("tanksight.simulator.client-timeout-ms", () -> "3000");
    registry.add(
        "tanksight.simulator.internal-service-token",
        () -> "test-internal-service-token-at-least-32-bytes");
  }

  @Test
  void enforcesAdminRbacAndCsrfDoubleSubmitOnSimulatorEndpoints() throws Exception {
    when(scenarioControl.getState())
        .thenReturn(new SimulatorState(SimulationScenario.NORMAL, null, 5000, 0, null));
    when(scenarioControl.executeTick(null)).thenReturn(0);

    mockMvc.perform(get("/api/v1/admin/simulator/scenarios")).andExpect(status().isUnauthorized());

    String citizen = signToken("CITIZEN", "tanksight-api", "access");
    String admin = signToken("ADMIN", "tanksight-api", "access");
    String wrongAud = signToken("ADMIN", "other-api", "access");
    String wrongType = signToken("ADMIN", "tanksight-api", "refresh");

    mockMvc
        .perform(get("/api/v1/admin/simulator/scenarios").cookie(new Cookie("TS_ACCESS", citizen)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/v1/admin/simulator/scenarios").cookie(new Cookie("TS_ACCESS", wrongAud)))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(get("/api/v1/admin/simulator/scenarios").cookie(new Cookie("TS_ACCESS", wrongType)))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(get("/api/v1/admin/simulator/scenarios").cookie(new Cookie("TS_ACCESS", admin)))
        .andExpect(status().isOk());

    mockMvc
        .perform(post("/api/v1/admin/simulator/tick").cookie(new Cookie("TS_ACCESS", admin)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post("/api/v1/admin/simulator/tick")
                .cookie(new Cookie("TS_ACCESS", admin), new Cookie("XSRF-TOKEN", "  "))
                .header("X-XSRF-TOKEN", "  "))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post("/api/v1/admin/simulator/tick")
                .cookie(new Cookie("TS_ACCESS", admin), new Cookie("XSRF-TOKEN", "tok-1"))
                .header("X-XSRF-TOKEN", "tok-2"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post("/api/v1/admin/simulator/tick")
                .cookie(new Cookie("TS_ACCESS", admin), new Cookie("XSRF-TOKEN", "tok-1"))
                .header("X-XSRF-TOKEN", "tok-1")
                .contentType(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk());
  }

  @Test
  void throwsHelpfulExceptionWhenPublicKeyFileMissing(@TempDir Path dir) {
    Path missing = dir.resolve("absent.pem");
    assertThatThrownBy(() -> SimulatorSecurityConfig.loadPublicKey(missing))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Failed to load JWT RSA public key");
    assertThat(mock(ScenarioControlUseCase.class)).isNotNull();
  }

  private static KeyPair generateKeyPair() {
    try {
      KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
      gen.initialize(2048);
      return gen.generateKeyPair();
    } catch (Exception ex) {
      throw new IllegalStateException(ex);
    }
  }

  private static Path writePublicKey(KeyPair pair) {
    try {
      Path file = Files.createTempFile("sim-pub-", ".pem");
      Files.writeString(
          file,
          "-----BEGIN PUBLIC KEY-----\n"
              + Base64.getMimeEncoder(64, new byte[] {'\n'})
                  .encodeToString(pair.getPublic().getEncoded())
              + "\n-----END PUBLIC KEY-----\n");
      return file;
    } catch (Exception ex) {
      throw new IllegalStateException(ex);
    }
  }

  private static String signToken(String role, String aud, String typ) throws Exception {
    Instant now = Instant.now();
    JWTClaimsSet claims =
        new JWTClaimsSet.Builder()
            .subject(UUID.randomUUID().toString())
            .issuer("https://tanksight.localhost")
            .audience(aud)
            .jwtID(UUID.randomUUID().toString())
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plusSeconds(600)))
            .claim("typ", typ)
            .claim("roles", List.of(role))
            .build();
    SignedJWT jwt =
        new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("k1").build(), claims);
    jwt.sign(new RSASSASigner((RSAPrivateKey) KEY_PAIR.getPrivate()));
    return jwt.serialize();
  }
}
