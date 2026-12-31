package ar.gob.santotome.tanksight.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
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
class IdentityIntegrationTest {

  @Container
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

  @Container
  static final GenericContainer<?> REDIS =
      new GenericContainer<>("redis:8.12.2-alpine").withExposedPorts(6379);

  private static Path tempKeyDir;
  private static Path privateKeyPath;
  private static Path publicKeyPath;

  @Autowired private MockMvc mockMvc;
  @Autowired private JsonMapper jsonMapper;

  @BeforeAll
  static void generateKeys() throws Exception {
    tempKeyDir = Files.createTempDirectory("tanksight-identity-keys");
    KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
    generator.initialize(2048);
    KeyPair pair = generator.generateKeyPair();

    privateKeyPath = tempKeyDir.resolve("jwt-private.pem");
    publicKeyPath = tempKeyDir.resolve("jwt-public.pem");
    Files.writeString(
        privateKeyPath,
        "-----BEGIN PRIVATE KEY-----\n"
            + Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(pair.getPrivate().getEncoded())
            + "\n-----END PRIVATE KEY-----\n");
    Files.writeString(
        publicKeyPath,
        "-----BEGIN PUBLIC KEY-----\n"
            + Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(pair.getPublic().getEncoded())
            + "\n-----END PUBLIC KEY-----\n");
  }

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("DB_URL", POSTGRES::getJdbcUrl);
    registry.add("DB_USER", POSTGRES::getUsername);
    registry.add("DB_PASSWORD", POSTGRES::getPassword);
    registry.add("REDIS_HOST", REDIS::getHost);
    registry.add("REDIS_PORT", () -> REDIS.getMappedPort(6379));
    registry.add("REDIS_PASSWORD", () -> "");
    registry.add("CONSUL_HOST", () -> "127.0.0.1");
    registry.add("CONSUL_PORT", () -> "8500");
    registry.add("spring.cloud.consul.enabled", () -> "false");
    registry.add("spring.cloud.consul.config.enabled", () -> "false");
    registry.add("spring.cloud.consul.discovery.enabled", () -> "false");
    registry.add("COOKIE_SECURE", () -> "true");
    registry.add("COOKIE_SAME_SITE", () -> "Strict");
    registry.add("COOKIE_ACCESS_NAME", () -> "TS_ACCESS");
    registry.add("COOKIE_REFRESH_NAME", () -> "TS_REFRESH");
    registry.add("COOKIE_CSRF_NAME", () -> "XSRF-TOKEN");
    registry.add("JWT_ISSUER", () -> "https://tanksight.localhost");
    registry.add("JWT_AUDIENCE", () -> "tanksight-api");
    registry.add("JWT_ACCESS_TTL_SECONDS", () -> "900");
    registry.add("JWT_REFRESH_TTL_SECONDS", () -> "3600");
    registry.add("JWT_KEY_ID", () -> "test-key-1");
    registry.add("JWT_PRIVATE_KEY_PATH", () -> privateKeyPath.toAbsolutePath().toString());
    registry.add("JWT_PUBLIC_KEY_PATH", () -> publicKeyPath.toAbsolutePath().toString());
    registry.add("VERIFICATION_TOKEN_TTL_SECONDS", () -> "600");
    registry.add("MAX_PAGE_SIZE", () -> "50");
    registry.add(
        "IDENTITY_SEED_PATH",
        () -> Path.of("../../seeds/identity-mock.seed.json").toAbsolutePath().normalize().toString());
    registry.add("IDENTITY_MOCK_ADAPTERS_ENABLED", () -> "true");
    registry.add("IDENTITY_DEMO_SEED_ENABLED", () -> "true");
    registry.add("ARGON2_SALT_LENGTH", () -> "16");
    registry.add("ARGON2_HASH_LENGTH", () -> "32");
    registry.add("ARGON2_PARALLELISM", () -> "1");
    registry.add("ARGON2_MEMORY_KB", () -> "8192");
    registry.add("ARGON2_ITERATIONS", () -> "1");
    registry.add("DEMO_ADMIN_PASSWORD", () -> "AdminDemoPass2026!");
    registry.add("DEMO_OPERATOR_PASSWORD", () -> "OperDemoPass2026!");
    registry.add("DEMO_CREW_PASSWORD", () -> "CrewDemoPass2026!");
    registry.add("DEMO_CITIZEN_PASSWORD", () -> "CitizenDemoPass2026!");
    registry.add("INTERNAL_SERVICE_TOKEN", () -> "test-internal-service-token-at-least-32-bytes");
  }

  @Test
  void fullAuthLifecycleCookieSecurityCsrfReuseDetectionAndRbac() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/auth/customers/lookup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"customerNumber\":\"10000102\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("AVAILABLE"))
        .andExpect(jsonPath("$.firstName").value("M****"))
        .andExpect(jsonPath("$.dni").value("32***555"))
        .andExpect(jsonPath("$.sectorCode").value("ZONE-GRAL-PAZ"));

    mockMvc
        .perform(
            post("/api/v1/auth/customers/lookup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"customerNumber\":\"10000101\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("ALREADY_REGISTERED"))
        .andExpect(jsonPath("$.dni").doesNotExist())
        .andExpect(jsonPath("$.firstName").doesNotExist());

    mockMvc
        .perform(
            post("/api/v1/auth/recovery")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"martin.gomez@example.com\"}"))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.status").value("ACCEPTED"));

    MvcResult verifyResult =
        mockMvc
            .perform(
                post("/api/v1/auth/identity/verify")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"dni":"32444555","fullName":"Martin Gomez","birthDate":"1991-09-25","customerNumber":"10000102"}
                        """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.verificationToken").isNotEmpty())
            .andReturn();
    String verificationToken =
        jsonMapper
            .readTree(verifyResult.getResponse().getContentAsString())
            .get("verificationToken")
            .asText();

    MvcResult registerResult =
        mockMvc
            .perform(
                post("/api/v1/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {
                          "verificationToken":"%s",
                          "email":"martin.gomez@example.com",
                          "password":"CitizenStrongPassword2026!",
                          "firstName":"Martín",
                          "lastName":"Gómez",
                          "phone":"+54 9 342 512 3456",
                          "preferredContactChannel":"WHATSAPP",
                          "streetName":"Iriondo",
                          "streetNumber":"2450",
                          "apartment":"2B",
                          "sectorCode":"ZONE-GRAL-PAZ",
                          "supplyRelationship":"OWNER",
                          "connectionType":"RESIDENTIAL",
                          "termsAccepted":true,
                          "truthDeclared":true,
                          "alertsOptIn":true
                        }
                        """
                            .formatted(verificationToken)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.roles[0]").value("CITIZEN"))
            .andReturn();
    assertThat(registerResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
    String citizenId =
        jsonMapper.readTree(registerResult.getResponse().getContentAsString()).get("id").asText();

    mockMvc
        .perform(
            post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "verificationToken":"%s",
                      "email":"replay@example.com",
                      "password":"CitizenStrongPassword2026!",
                      "firstName":"Martín",
                      "lastName":"Gómez",
                      "phone":"+54 9 342 512 3456",
                      "preferredContactChannel":"EMAIL",
                      "streetName":"Iriondo",
                      "streetNumber":"2450",
                      "sectorCode":"ZONE-GRAL-PAZ",
                      "supplyRelationship":"OWNER",
                      "connectionType":"RESIDENTIAL",
                      "termsAccepted":true,
                      "truthDeclared":true,
                      "alertsOptIn":false
                    }
                    """
                        .formatted(verificationToken)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("VERIFICATION_TOKEN_INVALID"));

    MvcResult loginResult =
        mockMvc
            .perform(
                post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"identifier":"martin.gomez@example.com","password":"CitizenStrongPassword2026!"}
                        """))
            .andExpect(status().isOk())
            .andReturn();

    List<String> cookies = loginResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
    String accessHeader = cookies.stream().filter(c -> c.startsWith("TS_ACCESS=")).findFirst().orElseThrow();
    String refreshHeader = cookies.stream().filter(c -> c.startsWith("TS_REFRESH=")).findFirst().orElseThrow();
    String csrfHeader = cookies.stream().filter(c -> c.startsWith("XSRF-TOKEN=")).findFirst().orElseThrow();

    assertThat(accessHeader).contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api");
    assertThat(refreshHeader).contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api/v1/auth");
    assertThat(csrfHeader).contains("Secure", "SameSite=Strict", "Path=/").doesNotContain("HttpOnly");

    String accessToken = extractCookieValue(accessHeader);
    String refreshToken = extractCookieValue(refreshHeader);
    String csrfToken = extractCookieValue(csrfHeader);

    JsonNode jwtPayload = decodeJwtPayload(accessToken);
    assertThat(jwtPayload.has("dni")).isFalse();
    assertThat(jwtPayload.has("email")).isFalse();
    assertThat(jwtPayload.get("sub").asText()).isEqualTo(citizenId);

    mockMvc
        .perform(get("/api/v1/auth/me").cookie(new Cookie("TS_ACCESS", accessToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value("martin.gomez@example.com"));

    mockMvc
        .perform(get("/api/v1/admin/users").cookie(new Cookie("TS_ACCESS", accessToken)))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(get("/api/v1/operator/crews").cookie(new Cookie("TS_ACCESS", accessToken)))
        .andExpect(status().isForbidden());

    MvcResult operatorLogin =
        mockMvc
            .perform(
                post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"identifier":"operator@tanksight.localhost","password":"OperDemoPass2026!"}
                        """))
            .andExpect(status().isOk())
            .andReturn();
    String operatorAccess =
        extractCookieValue(
            operatorLogin.getResponse().getHeaders(HttpHeaders.SET_COOKIE).stream()
                .filter(c -> c.startsWith("TS_ACCESS="))
                .findFirst()
                .orElseThrow());
    mockMvc
        .perform(get("/api/v1/operator/crews").cookie(new Cookie("TS_ACCESS", operatorAccess)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").isNotEmpty())
        .andExpect(jsonPath("$[0].fullName").value("Cuadrilla Zona Sur"))
        .andExpect(jsonPath("$[0].email").doesNotExist());

    mockMvc
        .perform(
            post("/api/v1/auth/refresh")
                .cookie(new Cookie("TS_REFRESH", refreshToken), new Cookie("XSRF-TOKEN", csrfToken)))
        .andExpect(status().isForbidden());

    MvcResult refreshResult =
        mockMvc
            .perform(
                post("/api/v1/auth/refresh")
                    .cookie(
                        new Cookie("TS_REFRESH", refreshToken), new Cookie("XSRF-TOKEN", csrfToken))
                    .header("X-XSRF-TOKEN", csrfToken))
            .andExpect(status().isOk())
            .andReturn();
    String rotatedRefresh =
        extractCookieValue(
            refreshResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE).stream()
                .filter(c -> c.startsWith("TS_REFRESH="))
                .findFirst()
                .orElseThrow());
    String rotatedCsrf =
        extractCookieValue(
            refreshResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE).stream()
                .filter(c -> c.startsWith("XSRF-TOKEN="))
                .findFirst()
                .orElseThrow());

    mockMvc
        .perform(
            post("/api/v1/auth/refresh")
                .cookie(
                    new Cookie("TS_REFRESH", refreshToken), new Cookie("XSRF-TOKEN", rotatedCsrf))
                .header("X-XSRF-TOKEN", rotatedCsrf))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("REFRESH_REUSE_DETECTED"));

    mockMvc
        .perform(
            post("/api/v1/auth/refresh")
                .cookie(
                    new Cookie("TS_REFRESH", rotatedRefresh), new Cookie("XSRF-TOKEN", rotatedCsrf))
                .header("X-XSRF-TOKEN", rotatedCsrf))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("REFRESH_REUSE_DETECTED"));

    mockMvc
        .perform(
            post("/api/v1/auth/logout")
                .cookie(new Cookie("TS_ACCESS", accessToken), new Cookie("XSRF-TOKEN", csrfToken)))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            post("/api/v1/auth/logout")
                .cookie(new Cookie("TS_ACCESS", accessToken), new Cookie("XSRF-TOKEN", csrfToken))
                .header("X-XSRF-TOKEN", csrfToken))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(get("/api/v1/auth/me").cookie(new Cookie("TS_ACCESS", accessToken)))
        .andExpect(status().isUnauthorized());

    mockMvc
        .perform(get("/internal/v1/customers/by-user/" + citizenId))
        .andExpect(status().isUnauthorized());

    mockMvc
        .perform(
            get("/internal/v1/customers/by-user/" + citizenId)
                .header("X-Internal-Service-Token", "wrong-token"))
        .andExpect(status().isUnauthorized());

    mockMvc
        .perform(
            get("/internal/v1/customers/by-user/" + citizenId)
                .header("X-Internal-Service-Token", "test-internal-service-token-at-least-32-bytes"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.customerNumber").value("10000102"))
        .andExpect(jsonPath("$.zoneCode").value("ZONE-GRAL-PAZ"));

    mockMvc
        .perform(
            get("/internal/v1/jwks")
                .header("X-Internal-Service-Token", "test-internal-service-token-at-least-32-bytes"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.keys[0].kid").value("test-key-1"));

    MvcResult adminLogin =
        mockMvc
            .perform(
                post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"identifier":"admin@tanksight.localhost","password":"AdminDemoPass2026!"}
                        """))
            .andExpect(status().isOk())
            .andReturn();
    String adminAccess =
        extractCookieValue(
            adminLogin.getResponse().getHeaders(HttpHeaders.SET_COOKIE).stream()
                .filter(c -> c.startsWith("TS_ACCESS="))
                .findFirst()
                .orElseThrow());
    String adminCsrf =
        extractCookieValue(
            adminLogin.getResponse().getHeaders(HttpHeaders.SET_COOKIE).stream()
                .filter(c -> c.startsWith("XSRF-TOKEN="))
                .findFirst()
                .orElseThrow());

    mockMvc
        .perform(
            get("/api/v1/admin/users?page=0&size=500")
                .cookie(new Cookie("TS_ACCESS", adminAccess)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.size").value(50))
        .andExpect(jsonPath("$.totalElements").isNumber());

    MvcResult createdInternal =
        mockMvc
            .perform(
                post("/api/v1/admin/users")
                    .cookie(
                        new Cookie("TS_ACCESS", adminAccess),
                        new Cookie("XSRF-TOKEN", adminCsrf))
                    .header("X-XSRF-TOKEN", adminCsrf)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"email":"crew2@tanksight.localhost","fullName":"Cuadrilla 2","password":"StrongCrewPassword2026!","roles":["CREW"]}
                        """))
            .andExpect(status().isCreated())
            .andReturn();
    String crew2Id =
        jsonMapper.readTree(createdInternal.getResponse().getContentAsString()).get("id").asText();

    mockMvc
        .perform(
            patch("/api/v1/admin/users/" + crew2Id)
                .cookie(
                    new Cookie("TS_ACCESS", adminAccess), new Cookie("XSRF-TOKEN", adminCsrf))
                .header("X-XSRF-TOKEN", adminCsrf)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"fullName":"Cuadrilla Dos","roles":["CREW"],"enabled":false}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.enabled").value(false));

    mockMvc
        .perform(get("/api/v1/admin/customers").cookie(new Cookie("TS_ACCESS", adminAccess)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").isNumber());

    mockMvc
        .perform(
            post("/api/v1/admin/customers")
                .cookie(
                    new Cookie("TS_ACCESS", adminAccess), new Cookie("XSRF-TOKEN", adminCsrf))
                .header("X-XSRF-TOKEN", adminCsrf)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"customerNumber":"99900100","dni":"39123456","fullName":"Test Padron","address":"Calle 123","zoneCode":"ZONE-CENTRO","active":true}
                    """))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.customerNumber").value("99900100"));

    mockMvc
        .perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"32444555\",\"password\":\"CitizenStrongPassword2026!\"}"))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            post("/api/v1/auth/refresh")
                .cookie(new Cookie("TS_REFRESH", "not-a-valid-jwt"), new Cookie("XSRF-TOKEN", adminCsrf))
                .header("X-XSRF-TOKEN", adminCsrf))
        .andExpect(status().isUnauthorized());

    mockMvc
        .perform(
            post("/api/v1/auth/refresh")
                .cookie(new Cookie("TS_REFRESH", adminAccess), new Cookie("XSRF-TOKEN", adminCsrf))
                .header("X-XSRF-TOKEN", adminCsrf))
        .andExpect(status().isUnauthorized());

    mockMvc
        .perform(
            post("/api/v1/auth/logout")
                .cookie(new Cookie("TS_ACCESS", adminAccess)))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            post("/api/v1/auth/logout")
                .cookie(new Cookie("TS_ACCESS", adminAccess), new Cookie("XSRF-TOKEN", " "))
                .header("X-XSRF-TOKEN", " "))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            post("/api/v1/auth/logout")
                .cookie(new Cookie("TS_ACCESS", adminAccess), new Cookie("XSRF-TOKEN", adminCsrf))
                .header("X-XSRF-TOKEN", "mismatch"))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            post("/api/v1/auth/logout")
                .cookie(new Cookie("TS_ACCESS", adminAccess), new Cookie("XSRF-TOKEN", adminCsrf))
                .header("X-XSRF-TOKEN", adminCsrf))
        .andExpect(status().isNoContent());

    MvcResult provisionalVerify =
        mockMvc
            .perform(
                post("/api/v1/auth/identity/verify")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"dni":"38555444","fullName":"Diego Navarro","birthDate":"1994-07-14","provisional":true}
                        """))
            .andExpect(status().isOk())
            .andReturn();
    String provisionalToken =
        jsonMapper
            .readTree(provisionalVerify.getResponse().getContentAsString())
            .get("verificationToken")
            .asText();

    MvcResult provisionalRegister =
        mockMvc
            .perform(
                post("/api/v1/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {
                          "verificationToken":"%s",
                          "email":"diego.navarro@example.com",
                          "password":"CitizenStrongPassword2026!",
                          "firstName":"Diego",
                          "lastName":"Navarro",
                          "phone":"+54 9 342 599 1122",
                          "preferredContactChannel":"EMAIL",
                          "streetName":"San Martín",
                          "streetNumber":"1520",
                          "sectorCode":"ZONE-CENTRO",
                          "supplyRelationship":"TENANT",
                          "connectionType":"RESIDENTIAL",
                          "termsAccepted":true,
                          "truthDeclared":true,
                          "alertsOptIn":false,
                          "useVerifiedProfile":false
                        }
                        """
                            .formatted(provisionalToken)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.verificationStatus").value("PENDING"))
            .andReturn();
    JsonNode provisionalBody =
        jsonMapper.readTree(provisionalRegister.getResponse().getContentAsString());
    String provisionalUserId = provisionalBody.get("id").asText();
    String provisionalCode = provisionalBody.get("customerNumber").asText();
    assertThat(provisionalCode).matches("^9[0-9]{7}$");

    mockMvc
        .perform(
            get("/internal/v1/customers/by-user/" + provisionalUserId)
                .header("X-Internal-Service-Token", "test-internal-service-token-at-least-32-bytes"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.customerNumber").value(provisionalCode))
        .andExpect(jsonPath("$.zoneCode").value("ZONE-CENTRO"));
  }

  private static String extractCookieValue(String setCookieHeader) {
    String pair = setCookieHeader.split(";", 2)[0];
    return pair.substring(pair.indexOf('=') + 1);
  }

  private JsonNode decodeJwtPayload(String jwt) {
    String[] parts = jwt.split("\\.");
    byte[] decoded = Base64.getUrlDecoder().decode(parts[1]);
    return jsonMapper.readTree(decoded);
  }
}
