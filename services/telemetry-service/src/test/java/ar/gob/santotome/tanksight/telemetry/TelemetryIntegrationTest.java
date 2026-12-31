package ar.gob.santotome.tanksight.telemetry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ar.gob.santotome.tanksight.telemetry.domain.model.TankGeometryType;
import ar.gob.santotome.tanksight.telemetry.domain.model.TankSpec;
import ar.gob.santotome.tanksight.telemetry.domain.port.TankConfigPort;
import ar.gob.santotome.tanksight.telemetry.infrastructure.out.messaging.TelemetryOutboxPublisher;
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
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(
    properties = {
      "CONSUL_HOST=127.0.0.1",
      "CONSUL_PORT=8500",
      "spring.cloud.consul.enabled=false",
      "spring.cloud.consul.config.enabled=false",
      "spring.cloud.consul.discovery.enabled=false"
    })
@AutoConfigureMockMvc
@Testcontainers
class TelemetryIntegrationTest {

  @Container
  static final PostgreSQLContainer POSTGRES =
      new PostgreSQLContainer(
          DockerImageName.parse("timescale/timescaledb-ha:pg18.7-ts2.32.3-all")
              .asCompatibleSubstituteFor("postgres"));

  @Container
  static final KafkaContainer KAFKA =
      new KafkaContainer(DockerImageName.parse("apache/kafka:4.4.0"));

  private static KeyPair keyPair;
  private static Path publicKeyPath;

  @Autowired private MockMvc mockMvc;
  @Autowired private JsonMapper jsonMapper;
  @Autowired private TelemetryOutboxPublisher outboxPublisher;
  @MockitoBean private TankConfigPort tankConfigPort;

  @BeforeAll
  static void generateKeys() throws Exception {
    Path tempDir = Files.createTempDirectory("tanksight-telemetry-keys");
    KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
    generator.initialize(2048);
    keyPair = generator.generateKeyPair();
    publicKeyPath = tempDir.resolve("jwt-public.pem");
    Files.writeString(
        publicKeyPath,
        "-----BEGIN PUBLIC KEY-----\n"
            + Base64.getMimeEncoder(64, new byte[] {'\n'})
                .encodeToString(keyPair.getPublic().getEncoded())
            + "\n-----END PUBLIC KEY-----\n");
  }

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("DB_URL", POSTGRES::getJdbcUrl);
    registry.add("DB_USER", POSTGRES::getUsername);
    registry.add("DB_PASSWORD", POSTGRES::getPassword);
    registry.add("KAFKA_BOOTSTRAP_SERVERS", KAFKA::getBootstrapServers);
    registry.add("COOKIE_ACCESS_NAME", () -> "TS_ACCESS");
    registry.add("JWT_ISSUER", () -> "https://tanksight.localhost");
    registry.add("JWT_AUDIENCE", () -> "tanksight-api");
    registry.add("JWT_PUBLIC_KEY_PATH", () -> publicKeyPath.toAbsolutePath().toString());
    registry.add("MAX_PAGE_SIZE", () -> "50");
    registry.add("NETWORK_SERVICE_INTERNAL_URL", () -> "http://network-service");
    registry.add("NETWORK_CHANGED_TOPIC", () -> "network.changed.v1");
    registry.add("TELEMETRY_SAMPLED_TOPIC", () -> "telemetry.sampled.v1");
    registry.add("TELEMETRY_OUTBOX_POLL_MS", () -> "60000");
    registry.add("TELEMETRY_OUTBOX_BATCH_SIZE", () -> "50");
    registry.add("TELEMETRY_CLIENT_TIMEOUT_MS", () -> "2000");
    registry.add("INTERNAL_SERVICE_TOKEN", () -> "test-internal-service-token-at-least-32-bytes");
  }

  @Test
  void ingestsIdempotentlyPersistsHypertablePublishesOutboxAndSanitizesPublicMetrics()
      throws Exception {
    UUID tankId = UUID.randomUUID();
    TankSpec tank =
        new TankSpec(
            tankId,
            "CIST-NORTE",
            TankGeometryType.PRISMATIC,
            null,
            1050.0,
            4.0,
            4200.0,
            260.0,
            240.0,
            true);
    when(tankConfigPort.findById(tankId)).thenReturn(Optional.of(tank));

    Instant sampledAt = Instant.now().minusSeconds(30);
    String body =
        """
        {
          "tankId": "%s",
          "sampledAt": "%s",
          "inflowM3h": 90.0,
          "outflowM3h": 270.0,
          "levelMeters": 1.0,
          "source": "simulator"
        }
        """
            .formatted(tankId, sampledAt);

    mockMvc
        .perform(
            post("/internal/v1/telemetry")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isUnauthorized());

    mockMvc
        .perform(
            post("/internal/v1/telemetry")
                .header("X-Internal-Service-Token", "test-internal-service-token-at-least-32-bytes")
                .header("X-Correlation-Id", "corr-f3-test")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.levelPct").value(25.0))
        .andExpect(jsonPath("$.volumeM3").value(1050.0))
        .andExpect(jsonPath("$.etaMinutes").value(350.0));

    mockMvc
        .perform(
            post("/internal/v1/telemetry")
                .header("X-Internal-Service-Token", "test-internal-service-token-at-least-32-bytes")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.volumeM3").value(1050.0));

    String citizenToken = signAccessToken("CITIZEN");
    String crewToken = signAccessToken("CREW");
    String operatorToken = signAccessToken("OPERATOR");

    mockMvc
        .perform(get("/api/v1/public/metrics/flow?range=24h"))
        .andExpect(status().isUnauthorized());

    mockMvc
        .perform(
            get("/api/v1/operator/metrics/flow?range=24h")
                .cookie(new Cookie("TS_ACCESS", citizenToken)))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            get("/api/v1/operator/metrics/flow?range=24h").cookie(new Cookie("TS_ACCESS", crewToken)))
        .andExpect(status().isForbidden());

    MvcResult flowResult =
        mockMvc
            .perform(
                get("/api/v1/operator/metrics/flow?range=24h")
                    .cookie(new Cookie("TS_ACCESS", operatorToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.latestTotalInflowM3h").value(90.0))
            .andExpect(jsonPath("$.latestTotalOutflowM3h").value(270.0))
            .andReturn();
    assertThat(flowResult.getResponse().getContentAsString())
        .doesNotContain("tankId")
        .doesNotContain("CIST-NORTE")
        .doesNotContain("etaMinutes")
        .doesNotContain("levelPct");

    mockMvc
        .perform(
            get("/api/v1/operator/telemetry/latest").cookie(new Cookie("TS_ACCESS", citizenToken)))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            get("/api/v1/operator/telemetry/latest").cookie(new Cookie("TS_ACCESS", operatorToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].tankCode").value("CIST-NORTE"))
        .andExpect(jsonPath("$[0].etaMinutes").value(350.0));

    mockMvc
        .perform(
            get("/api/v1/operator/telemetry/tanks/" + tankId + "/history?range=24h&page=0&size=10")
                .cookie(new Cookie("TS_ACCESS", operatorToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1));

    int published = outboxPublisher.publishPendingBatch();
    assertThat(published).isEqualTo(1);

    try (KafkaConsumer<String, String> consumer =
        new KafkaConsumer<>(
            Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG,
                "telemetry-test-consumer-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class.getName(),
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class.getName()))) {
      consumer.subscribe(List.of("telemetry.sampled.v1"));
      ConsumerRecords<String, String> records = consumer.poll(Duration.ofSeconds(10));
      assertThat(records.count()).isEqualTo(1);
      JsonNode event = jsonMapper.readTree(records.iterator().next().value());
      assertThat(event.get("type").asText()).isEqualTo("telemetry.sampled.v1");
      assertThat(event.get("data").get("tankCode").asText()).isEqualTo("CIST-NORTE");
      assertThat(event.get("data").get("etaMinutes").asDouble()).isEqualTo(350.0);
    }
  }

  private static String signAccessToken(String role) throws Exception {
    Instant now = Instant.now();
    JWTClaimsSet claims =
        new JWTClaimsSet.Builder()
            .subject(UUID.randomUUID().toString())
            .issuer("https://tanksight.localhost")
            .audience("tanksight-api")
            .jwtID(UUID.randomUUID().toString())
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plusSeconds(600)))
            .claim("typ", "access")
            .claim("roles", List.of(role))
            .build();
    SignedJWT jwt =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("test-key-1").build(), claims);
    jwt.sign(new RSASSASigner((RSAPrivateKey) keyPair.getPrivate()));
    return jwt.serialize();
  }
}
