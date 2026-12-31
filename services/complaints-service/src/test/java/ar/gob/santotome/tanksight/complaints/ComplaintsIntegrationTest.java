package ar.gob.santotome.tanksight.complaints;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.CustomerSnapshot;
import ar.gob.santotome.tanksight.complaints.domain.model.ComplaintModels.ZoneRef;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.CustomerProfileClientPort;
import ar.gob.santotome.tanksight.complaints.domain.port.ComplaintsPorts.ZoneLookupClientPort;
import ar.gob.santotome.tanksight.complaints.infrastructure.out.messaging.ComplaintsOutboxPublisher;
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
class ComplaintsIntegrationTest {

  @Container
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

  @Container
  static final KafkaContainer KAFKA =
      new KafkaContainer(DockerImageName.parse("apache/kafka:4.4.0"));

  private static KeyPair keyPair;
  private static Path publicKeyPath;

  @Autowired private MockMvc mockMvc;
  @Autowired private JsonMapper jsonMapper;
  @Autowired private ComplaintsOutboxPublisher outboxPublisher;
  @MockitoBean private CustomerProfileClientPort customerProfileClient;
  @MockitoBean private ZoneLookupClientPort zoneLookupClient;

  @BeforeAll
  static void generateKeys() throws Exception {
    Path tempDir = Files.createTempDirectory("tanksight-complaints-keys");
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
    registry.add("IDENTITY_SERVICE_INTERNAL_URL", () -> "http://identity-service");
    registry.add("NETWORK_SERVICE_INTERNAL_URL", () -> "http://network-service");
    registry.add("COMPLAINT_CHANGED_TOPIC", () -> "complaint.changed.v1");
    registry.add("COMPLAINTS_SEED_ENABLED", () -> "true");
    registry.add(
        "COMPLAINTS_SEED_PATH",
        () ->
            Path.of("../../seeds/complaint-categories.seed.json")
                .toAbsolutePath()
                .normalize()
                .toString());
    registry.add("COMPLAINTS_OUTBOX_POLL_MS", () -> "60000");
    registry.add("COMPLAINTS_OUTBOX_BATCH_SIZE", () -> "50");
    registry.add("COMPLAINTS_CLIENT_TIMEOUT_MS", () -> "2000");
    registry.add("INTERNAL_SERVICE_TOKEN", () -> "test-internal-service-token-at-least-32-bytes");
  }

  @Test
  void enforcesOwnershipFullTriageCrewLifecycleAndZeroPiiOutbox() throws Exception {
    UUID citizen1 = UUID.randomUUID();
    UUID citizen2 = UUID.randomUUID();
    UUID operator = UUID.randomUUID();
    UUID crew = UUID.randomUUID();
    UUID zoneId = UUID.randomUUID();

    when(customerProfileClient.findByUserId(citizen1))
        .thenReturn(
            Optional.of(
                new CustomerSnapshot("ST-000101", "Av. 7 de Marzo 1840", "ZONE-CENTRO")));
    when(zoneLookupClient.findByCode("ZONE-CENTRO"))
        .thenReturn(Optional.of(new ZoneRef(zoneId, "ZONE-CENTRO", "Centro")));

    MvcResult catRes =
        mockMvc
            .perform(get("/api/v1/public/complaint-categories"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(5))
            .andReturn();
    String categoryId =
        jsonMapper.readTree(catRes.getResponse().getContentAsString()).get(0).get("id").asText();

    String c1Token = signToken(citizen1, "CITIZEN");
    String c2Token = signToken(citizen2, "CITIZEN");
    String opToken = signToken(operator, "OPERATOR");
    String crewToken = signToken(crew, "CREW");

    MvcResult created =
        mockMvc
            .perform(
                post("/api/v1/citizen/complaints")
                    .cookie(new Cookie("TS_ACCESS", c1Token), new Cookie("XSRF-TOKEN", "csrf-1"))
                    .header("X-XSRF-TOKEN", "csrf-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"categoryId":"%s","description":"No tenemos agua desde la madrugada"}
                        """
                            .formatted(categoryId)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("NEW"))
            .andReturn();
    String complaintId =
        jsonMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();

    mockMvc
        .perform(
            get("/api/v1/citizen/complaints/" + complaintId)
                .cookie(new Cookie("TS_ACCESS", c2Token)))
        .andExpect(status().isNotFound());

    mockMvc
        .perform(
            patch("/api/v1/operator/complaints/" + complaintId)
                .cookie(new Cookie("TS_ACCESS", opToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "csrf-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"REVIEW\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("IN_REVIEW"));

    MvcResult assigned =
        mockMvc
            .perform(
                patch("/api/v1/operator/complaints/" + complaintId)
                    .cookie(new Cookie("TS_ACCESS", opToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                    .header("X-XSRF-TOKEN", "csrf-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"action\":\"ASSIGN\",\"crewUserId\":\"" + crew + "\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ASSIGNED"))
            .andReturn();
    String assignmentId =
        jsonMapper.readTree(assigned.getResponse().getContentAsString()).get("id").asText();

    mockMvc
        .perform(
            patch("/api/v1/crew/assignments/" + assignmentId)
                .cookie(new Cookie("TS_ACCESS", crewToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "csrf-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"START\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

    mockMvc
        .perform(
            patch("/api/v1/crew/assignments/" + assignmentId)
                .cookie(new Cookie("TS_ACCESS", crewToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "csrf-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"RESOLVE\",\"resolutionNotes\":\"Valvula reparada\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("RESOLVED"));

    mockMvc
        .perform(
            patch("/api/v1/operator/complaints/" + complaintId)
                .cookie(new Cookie("TS_ACCESS", opToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "csrf-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"CLOSE\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CLOSED"));

    String adminToken = signToken(UUID.randomUUID(), "ADMIN");
    mockMvc
        .perform(get("/api/v1/admin/complaint-categories").cookie(new Cookie("TS_ACCESS", adminToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(5));
    mockMvc
        .perform(
            post("/api/v1/admin/complaint-categories")
                .cookie(new Cookie("TS_ACCESS", adminToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "csrf-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"OTHER_TEST\",\"name\":\"Otro\",\"description\":\"Prueba\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.code").value("OTHER_TEST"));
    mockMvc
        .perform(get("/api/v1/citizen/complaints").cookie(new Cookie("TS_ACCESS", c1Token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1));
    mockMvc
        .perform(
            get("/api/v1/citizen/complaints/" + complaintId)
                .cookie(new Cookie("TS_ACCESS", c1Token)))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            get("/api/v1/operator/complaints?status=CLOSED")
                .cookie(new Cookie("TS_ACCESS", opToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1));
    mockMvc
        .perform(get("/api/v1/operator/complaints").cookie(new Cookie("TS_ACCESS", opToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1));
    mockMvc
        .perform(get("/api/v1/crew/assignments").cookie(new Cookie("TS_ACCESS", crewToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].addressSnapshot").value("Av. 7 de Marzo 1840"))
        .andExpect(jsonPath("$.items[0].zoneCode").value("ZONE-CENTRO"))
        .andExpect(jsonPath("$.items[0].categoryName").isNotEmpty())
        .andExpect(jsonPath("$.items[0].complaintDescription").value("No tenemos agua desde la madrugada"))
        .andExpect(jsonPath("$.items[0].resolutionNotes").value("Valvula reparada"));
    mockMvc
        .perform(
            post("/api/v1/citizen/complaints")
                .cookie(new Cookie("TS_ACCESS", c1Token), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "wrong-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":\"" + categoryId + "\",\"description\":\"Sin csrf valido\"}"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post("/api/v1/citizen/complaints")
                .cookie(new Cookie("TS_ACCESS", c1Token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":\"" + categoryId + "\",\"description\":\"Sin csrf cookie\"}"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post("/api/v1/citizen/complaints")
                .cookie(new Cookie("TS_ACCESS", c1Token), new Cookie("XSRF-TOKEN", " "))
                .header("X-XSRF-TOKEN", " ")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"categoryId\":\"" + categoryId + "\",\"description\":\"Blank csrf cookie\"}"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post("/api/v1/admin/complaint-categories")
                .cookie(new Cookie("TS_ACCESS", adminToken), new Cookie("XSRF-TOKEN", "csrf-1"))
                .header("X-XSRF-TOKEN", "csrf-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"INACTIVE_CAT\",\"name\":\"Inactiva\",\"description\":\"Desc\",\"active\":false}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.active").value(false));

    int published = outboxPublisher.publishPendingBatch();
    assertThat(published).isGreaterThanOrEqualTo(5);

    try (KafkaConsumer<String, String> consumer =
        new KafkaConsumer<>(
            Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG,
                "complaints-verify-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class.getName(),
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class.getName()))) {
      consumer.subscribe(List.of("complaint.changed.v1"));
      ConsumerRecords<String, String> records = consumer.poll(Duration.ofSeconds(10));
      assertThat(records.count()).isGreaterThanOrEqualTo(1);
      String raw = records.iterator().next().value();
      assertThat(raw)
          .contains("complaint.changed.v1")
          .doesNotContain("ST-000101")
          .doesNotContain("7 de Marzo")
          .doesNotContain("madrugada");
    }
  }

  private static String signToken(UUID userId, String role) throws Exception {
    Instant now = Instant.now();
    JWTClaimsSet claims =
        new JWTClaimsSet.Builder()
            .subject(userId.toString())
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
