package ar.gob.santotome.tanksight.alerting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ar.gob.santotome.tanksight.alerting.application.port.AlertingUseCase;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertRuleConfig;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertRuleType;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertSeverity;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.ComplaintEvent;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.TankContext;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.TelemetrySampleEvent;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertingContextModels.ZoneContext;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.AlertOutboxPort;
import ar.gob.santotome.tanksight.alerting.domain.port.AlertingPorts.NetworkMetadataPort;
import ar.gob.santotome.tanksight.alerting.infrastructure.config.AlertingProperties;
import ar.gob.santotome.tanksight.alerting.infrastructure.out.messaging.AlertOutboxPublisher;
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
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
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
import org.springframework.kafka.core.KafkaTemplate;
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
class AlertingIntegrationTest {

  @Container
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

  @Container
  static final KafkaContainer KAFKA =
      new KafkaContainer(DockerImageName.parse("apache/kafka:4.4.0"));

  private static KeyPair keyPair;
  private static Path publicKeyPath;

  @Autowired private MockMvc mockMvc;
  @Autowired private JsonMapper jsonMapper;
  @Autowired private AlertingUseCase alertingUseCase;
  @Autowired private AlertOutboxPublisher outboxPublisher;
  @Autowired private AlertOutboxPort alertOutboxPort;
  @Autowired private AlertingProperties alertingProperties;
  @Autowired private KafkaTemplate<String, String> kafkaTemplate;
  @MockitoBean private NetworkMetadataPort networkMetadata;

  @BeforeAll
  static void generateKeys() throws Exception {
    Path tempDir = Files.createTempDirectory("tanksight-alerting-keys");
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
    registry.add("COOKIE_CSRF_NAME", () -> "XSRF-TOKEN");
    registry.add("JWT_ISSUER", () -> "https://tanksight.localhost");
    registry.add("JWT_AUDIENCE", () -> "tanksight-api");
    registry.add("JWT_PUBLIC_KEY_PATH", () -> publicKeyPath.toAbsolutePath().toString());
    registry.add("MAX_PAGE_SIZE", () -> "50");
    registry.add("NETWORK_SERVICE_INTERNAL_URL", () -> "http://network-service");
    registry.add("TELEMETRY_SAMPLED_TOPIC", () -> "telemetry.sampled.v1");
    registry.add("NETWORK_CHANGED_TOPIC", () -> "network.changed.v1");
    registry.add("COMPLAINT_CHANGED_TOPIC", () -> "complaint.changed.v1");
    registry.add("ALERT_CHANGED_TOPIC", () -> "alert.changed.v1");
    registry.add("ALERTING_OUTBOX_POLL_MS", () -> "60000");
    registry.add("ALERTING_OUTBOX_BATCH_SIZE", () -> "50");
    registry.add("ALERTING_CLIENT_TIMEOUT_MS", () -> "2000");
    registry.add("INTERNAL_SERVICE_TOKEN", () -> "test-internal-service-token-at-least-32-bytes");
  }

  @Test
  void evaluatesHysteresisDeduplicatesSanitizesPublicAlertsHandlesLifecycleComplaintsAndDlt()
      throws Exception {
    UUID tankId = UUID.randomUUID();
    UUID zoneId = UUID.randomUUID();
    TankContext tank = new TankContext(tankId, "CIST-NORTE", 260.0, 240.0);
    ZoneContext zone = new ZoneContext(zoneId, "ZONE-NORTE", "Zona Norte", tankId);
    List<AlertRuleConfig> rules =
        List.of(
            new AlertRuleConfig(
                UUID.randomUUID(), AlertRuleType.CRITICAL_LEVEL, null, 20.0, null, 2, AlertSeverity.CRITICAL, true),
            new AlertRuleConfig(
                UUID.randomUUID(), AlertRuleType.COMPLAINT_CLUSTER, null, 5.0, 30, 1, AlertSeverity.CRITICAL, true));

    when(networkMetadata.getEnabledRules()).thenReturn(rules);
    when(networkMetadata.findTank(tankId)).thenReturn(Optional.of(tank));
    when(networkMetadata.findZoneByTank(tankId)).thenReturn(Optional.of(zone));
    when(networkMetadata.findZoneById(zoneId)).thenReturn(Optional.of(zone));

    Instant now = Instant.now();
    UUID ev1 = UUID.randomUUID();
    alertingUseCase.evaluateTelemetry(
        new TelemetrySampleEvent(ev1, tankId, "CIST-NORTE", now, 200.0, 240.0, 15.0, 90.0, "c1"));
    alertingUseCase.evaluateTelemetry(
        new TelemetrySampleEvent(ev1, tankId, "CIST-NORTE", now, 200.0, 240.0, 15.0, 90.0, "c1"));
    assertThat(alertingUseCase.listAllActiveAlerts()).isEmpty();

    alertingUseCase.evaluateTelemetry(
        new TelemetrySampleEvent(
            UUID.randomUUID(), tankId, "CIST-NORTE", now.plusSeconds(5), 200.0, 240.0, 14.0, 80.0, "c2"));
    assertThat(alertingUseCase.listAllActiveAlerts()).hasSize(1);

    alertingUseCase.evaluateTelemetry(
        new TelemetrySampleEvent(
            UUID.randomUUID(), tankId, "CIST-NORTE", now.plusSeconds(10), 200.0, 240.0, 13.0, 70.0, "c3"));
    assertThat(alertingUseCase.listAllActiveAlerts()).hasSize(1);

    MvcResult pubAlerts =
        mockMvc
            .perform(get("/api/v1/public/alerts"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.items[0].zoneCode").value("ZONE-NORTE"))
            .andReturn();
    assertThat(pubAlerts.getResponse().getContentAsString())
        .doesNotContain("CIST-NORTE")
        .doesNotContain("scopeId")
        .doesNotContain("observedValue");

    String operatorToken = signAccessToken("OPERATOR");
    MvcResult opAlerts =
        mockMvc
            .perform(get("/api/v1/operator/alerts").cookie(new Cookie("TS_ACCESS", operatorToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].tankCode").value("CIST-NORTE"))
            .andReturn();
    String alertId =
        jsonMapper
            .readTree(opAlerts.getResponse().getContentAsString())
            .get("items")
            .get(0)
            .get("id")
            .asText();

    mockMvc
        .perform(
            patch("/api/v1/operator/alerts/" + alertId)
                .cookie(new Cookie("TS_ACCESS", operatorToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"ACKNOWLEDGE\"}"))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            patch("/api/v1/operator/alerts/" + alertId)
                .cookie(
                    new Cookie("TS_ACCESS", operatorToken), new Cookie("XSRF-TOKEN", " "))
                .header("X-XSRF-TOKEN", " ")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"ACKNOWLEDGE\"}"))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            patch("/api/v1/operator/alerts/" + alertId)
                .cookie(
                    new Cookie("TS_ACCESS", operatorToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "wrong")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"ACKNOWLEDGE\"}"))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            patch("/api/v1/operator/alerts/" + alertId)
                .cookie(
                    new Cookie("TS_ACCESS", operatorToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "csrf-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"ACKNOWLEDGE\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));

    mockMvc
        .perform(
            get("/api/v1/public/alerts?activeOnly=true&page=-1&size=0"))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/v1/operator/alerts?status=ACKNOWLEDGED")
                .cookie(new Cookie("TS_ACCESS", operatorToken)))
        .andExpect(status().isOk());

    mockMvc
        .perform(get("/internal/v1/alerts/active"))
        .andExpect(status().isUnauthorized());

    mockMvc
        .perform(
            get("/internal/v1/alerts/active")
                .header("X-Internal-Service-Token", "test-internal-service-token-at-least-32-bytes"))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            patch("/api/v1/operator/alerts/" + alertId)
                .cookie(
                    new Cookie("TS_ACCESS", operatorToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "csrf-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"RESOLVE\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("RESOLVED"));

    for (int i = 0; i < 5; i++) {
      alertingUseCase.evaluateComplaint(
          new ComplaintEvent(UUID.randomUUID(), zoneId, now.plusSeconds(i), "cc-" + i));
    }
    assertThat(alertingUseCase.listAllActiveAlerts())
        .anyMatch(a -> a.ruleType() == AlertRuleType.COMPLAINT_CLUSTER && a.zoneId().equals(zoneId));

    int published = outboxPublisher.publishPendingBatch();
    assertThat(published).isGreaterThanOrEqualTo(4);
    assertThat(outboxPublisher.purgeExpiredOutbox()).isZero();
    AlertOutboxPublisher futurePublisher =
        new AlertOutboxPublisher(
            alertOutboxPort,
            kafkaTemplate,
            alertingProperties,
            Clock.fixed(Instant.now().plus(Duration.ofDays(8)), ZoneOffset.UTC),
            7);
    assertThat(futurePublisher.purgeExpiredOutbox()).isGreaterThanOrEqualTo(4);

    kafkaTemplate.send("telemetry.sampled.v1", "poison-key", "{\"bad\":true}").get();
    try (KafkaConsumer<String, String> dltConsumer =
        new KafkaConsumer<>(
            Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG,
                "dlt-verify-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class.getName(),
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class.getName()))) {
      dltConsumer.subscribe(List.of("telemetry.sampled.v1.DLT"));
      ConsumerRecords<String, String> dltRecords = dltConsumer.poll(Duration.ofSeconds(10));
      assertThat(dltRecords.count()).isGreaterThanOrEqualTo(1);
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
