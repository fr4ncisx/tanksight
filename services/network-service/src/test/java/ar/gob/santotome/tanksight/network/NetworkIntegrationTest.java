package ar.gob.santotome.tanksight.network;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ar.gob.santotome.tanksight.network.infrastructure.out.messaging.NetworkOutboxPublisher;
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
class NetworkIntegrationTest {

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
  @Autowired private NetworkOutboxPublisher outboxPublisher;

  @BeforeAll
  static void generateKeys() throws Exception {
    Path tempDir = Files.createTempDirectory("tanksight-network-keys");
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
    registry.add("NETWORK_CHANGED_TOPIC", () -> "network.changed.v1");
    registry.add("NETWORK_SEED_ENABLED", () -> "true");
    registry.add(
        "NETWORK_SEED_PATH",
        () ->
            Path.of("../../seeds/santo-tome-network.seed.json")
                .toAbsolutePath()
                .normalize()
                .toString());
    registry.add("NETWORK_OUTBOX_POLL_MS", () -> "60000");
    registry.add("NETWORK_OUTBOX_BATCH_SIZE", () -> "50");
    registry.add("INTERNAL_SERVICE_TOKEN", () -> "test-internal-service-token-at-least-32-bytes");
  }

  @Test
  void seedsSantoTomeEnforcesRbacPostGisValidationAndPublishesOutboxToKafka() throws Exception {
    MvcResult publicCuts =
        mockMvc
            .perform(get("/api/v1/public/scheduled-cuts"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.items[0].zoneCode").value("ZONE-ADELINA"))
            .andReturn();
    String publicJson = publicCuts.getResponse().getContentAsString();
    assertThat(publicJson)
        .doesNotContain("tankId")
        .doesNotContain("latitude")
        .doesNotContain("maxCapacityM3");

    String citizenToken = signAccessToken("CITIZEN");
    String operatorToken = signAccessToken("OPERATOR");
    String adminToken = signAccessToken("ADMIN");

    mockMvc
        .perform(get("/api/v1/operator/tanks").cookie(new Cookie("TS_ACCESS", citizenToken)))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(get("/api/v1/operator/tanks").cookie(new Cookie("TS_ACCESS", operatorToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(6));

    mockMvc
        .perform(get("/api/v1/admin/tanks").cookie(new Cookie("TS_ACCESS", operatorToken)))
        .andExpect(status().isForbidden());

    MvcResult sourcesResult =
        mockMvc
            .perform(get("/api/v1/admin/supply-sources").cookie(new Cookie("TS_ACCESS", adminToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2))
            .andReturn();
    String sourceId =
        jsonMapper
            .readTree(sourcesResult.getResponse().getContentAsString())
            .get("items")
            .get(0)
            .get("id")
            .asText();

    String createTankPayload =
        """
        {
          "code": "TANK-TEST-01",
          "name": "Tanque Prueba Norte",
          "geometryType": "CYLINDRICAL",
          "radiusMeters": 5.0,
          "maxHeightMeters": 4.0,
          "latitude": -31.665,
          "longitude": -60.761,
          "baselineInflowM3h": 100.0,
          "baselineOutflowM3h": 95.0,
          "supplySourceId": "%s",
          "dataConfidence": "ESTIMATED"
        }
        """
            .formatted(sourceId);

    mockMvc
        .perform(
            post("/api/v1/admin/tanks")
                .cookie(new Cookie("TS_ACCESS", adminToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(createTankPayload))
        .andExpect(status().isForbidden());

    MvcResult createdTank =
        mockMvc
            .perform(
                post("/api/v1/admin/tanks")
                    .cookie(
                        new Cookie("TS_ACCESS", adminToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                    .header("X-XSRF-TOKEN", "csrf-1")
                    .header("X-Correlation-Id", "corr-f2-test")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(createTankPayload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.maxCapacityM3").value(314.16))
            .andReturn();
    String tankId =
        jsonMapper.readTree(createdTank.getResponse().getContentAsString()).get("id").asText();

    String invalidPolygonPayload =
        """
        {
          "code": "ZONE-INVALID",
          "name": "Zona Invalida",
          "tankId": "%s",
          "polygonGeoJson": "{\\"type\\":\\"Polygon\\",\\"coordinates\\":[[[-60.7,-31.6],[-60.6,-31.7],[-60.7,-31.7],[-60.6,-31.6],[-60.7,-31.6]]]}"
        }
        """
            .formatted(tankId);

    mockMvc
        .perform(
            post("/api/v1/admin/zones")
                .cookie(new Cookie("TS_ACCESS", adminToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "csrf-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidPolygonPayload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_ZONE_POLYGON"));

    mockMvc
        .perform(get("/internal/v1/tanks"))
        .andExpect(status().isUnauthorized());

    mockMvc
        .perform(
            get("/internal/v1/tanks")
                .header("X-Internal-Service-Token", "wrong-token"))
        .andExpect(status().isUnauthorized());

    mockMvc
        .perform(
            get("/internal/v1/tanks")
                .header("X-Internal-Service-Token", "test-internal-service-token-at-least-32-bytes"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(7));

    mockMvc
        .perform(
            post("/api/v1/admin/supply-sources")
                .cookie(new Cookie("TS_ACCESS", adminToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "csrf-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"code":"SRC-TEST","name":"Pozo Prueba","sourceType":"WELL_FIELD","nominalInflowM3h":50.0,"dataConfidence":"ESTIMATED"}
                    """))
        .andExpect(status().isCreated());
    mockMvc
        .perform(
            patch("/api/v1/admin/supply-sources/" + sourceId)
                .cookie(new Cookie("TS_ACCESS", adminToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "csrf-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Fuente Actualizada\"}"))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            patch("/api/v1/admin/tanks/" + tankId)
                .cookie(new Cookie("TS_ACCESS", adminToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "csrf-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Tanque Actualizado\"}"))
        .andExpect(status().isOk());

    mockMvc
        .perform(get("/api/v1/admin/tanks").cookie(new Cookie("TS_ACCESS", adminToken)))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/v1/admin/zones").cookie(new Cookie("TS_ACCESS", adminToken)))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/v1/admin/alert-rules").cookie(new Cookie("TS_ACCESS", adminToken)))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/v1/operator/zones").cookie(new Cookie("TS_ACCESS", operatorToken)))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/v1/operator/scheduled-cuts").cookie(new Cookie("TS_ACCESS", operatorToken)))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/v1/operator/tanks/" + tankId).cookie(new Cookie("TS_ACCESS", operatorToken)))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            get("/internal/v1/tanks/" + tankId)
                .header("X-Internal-Service-Token", "test-internal-service-token-at-least-32-bytes"))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            get("/internal/v1/zones")
                .header("X-Internal-Service-Token", "test-internal-service-token-at-least-32-bytes"))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            get("/internal/v1/alert-rules")
                .header("X-Internal-Service-Token", "test-internal-service-token-at-least-32-bytes"))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            get("/internal/v1/scheduled-cuts/active")
                .header("X-Internal-Service-Token", "test-internal-service-token-at-least-32-bytes"))
        .andExpect(status().isOk());

    MvcResult createdZone =
        mockMvc
            .perform(
                post("/api/v1/admin/zones")
                    .cookie(
                        new Cookie("TS_ACCESS", adminToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                    .header("X-XSRF-TOKEN", "csrf-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"code":"ZONE-VALID-T","name":"Zona Valida","tankId":"%s","polygonGeoJson":"{\\"type\\":\\"Polygon\\",\\"coordinates\\":[[[-60.79,-31.67],[-60.78,-31.67],[-60.78,-31.68],[-60.79,-31.68],[-60.79,-31.67]]]}"}
                        """
                            .formatted(tankId)))
            .andExpect(status().isCreated())
            .andReturn();
    String zoneId =
        jsonMapper.readTree(createdZone.getResponse().getContentAsString()).get("id").asText();
    mockMvc
        .perform(
            patch("/api/v1/admin/zones/" + zoneId)
                .cookie(new Cookie("TS_ACCESS", adminToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "csrf-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Zona Editada\"}"))
        .andExpect(status().isOk());

    MvcResult createdRule =
        mockMvc
            .perform(
                post("/api/v1/admin/alert-rules")
                    .cookie(
                        new Cookie("TS_ACCESS", adminToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                    .header("X-XSRF-TOKEN", "csrf-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"ruleType":"LOW_ETA","tankId":"%s","thresholdValue":240.0,"confirmationReadings":2,"severity":"WARNING"}
                        """
                            .formatted(tankId)))
            .andExpect(status().isCreated())
            .andReturn();
    String ruleId =
        jsonMapper.readTree(createdRule.getResponse().getContentAsString()).get("id").asText();
    mockMvc
        .perform(
            patch("/api/v1/admin/alert-rules/" + ruleId)
                .cookie(new Cookie("TS_ACCESS", adminToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "csrf-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"thresholdValue\":200.0,\"enabled\":true}"))
        .andExpect(status().isOk());

    MvcResult createdCut =
        mockMvc
            .perform(
                post("/api/v1/operator/scheduled-cuts")
                    .cookie(
                        new Cookie("TS_ACCESS", operatorToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                    .header("X-XSRF-TOKEN", "csrf-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"zoneId":"%s","startsAt":"%s","endsAt":"%s","reason":"Mantenimiento red"}
                        """
                            .formatted(
                                zoneId,
                                Instant.now().plusSeconds(3600),
                                Instant.now().plusSeconds(7200))))
            .andExpect(status().isCreated())
            .andReturn();
    String cutId =
        jsonMapper.readTree(createdCut.getResponse().getContentAsString()).get("id").asText();
    mockMvc
        .perform(
            patch("/api/v1/operator/scheduled-cuts/" + cutId)
                .cookie(
                    new Cookie("TS_ACCESS", operatorToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "csrf-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Mantenimiento ampliado\"}"))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            delete("/api/v1/operator/scheduled-cuts/" + cutId)
                .cookie(
                    new Cookie("TS_ACCESS", operatorToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "csrf-1"))
        .andExpect(status().isNoContent());

    int published = outboxPublisher.publishPendingBatch();
    assertThat(published).isGreaterThanOrEqualTo(1);

    try (KafkaConsumer<String, String> consumer =
        new KafkaConsumer<>(
            Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG,
                "network-test-consumer-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class.getName(),
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class.getName()))) {
      consumer.subscribe(List.of("network.changed.v1"));
      ConsumerRecords<String, String> records = consumer.poll(Duration.ofSeconds(10));
      assertThat(records.count()).isGreaterThanOrEqualTo(1);
      JsonNode event = jsonMapper.readTree(records.iterator().next().value());
      assertThat(event.get("type").asText()).isEqualTo("network.changed.v1");
      assertThat(event.get("version").asInt()).isEqualTo(1);
      assertThat(event.get("source").asText()).isEqualTo("network-service");
      assertThat(event.get("data").has("entityType")).isTrue();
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
