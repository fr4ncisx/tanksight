package ar.gob.santotome.tanksight.gateway.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.ServerAuthenticationConverter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Configuration
@EnableWebFluxSecurity
public class GatewaySecurityConfig {

  private static final Logger log = LoggerFactory.getLogger(GatewaySecurityConfig.class);

  @Bean
  public SecurityWebFilterChain securityWebFilterChain(
      ServerHttpSecurity http,
      GatewayProperties properties,
      ReactiveJwtDecoder jwtDecoder,
      ReactiveStringRedisTemplate redisTemplate,
      CorsConfigurationSource corsConfigurationSource) {
    return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
        .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
        .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
        .cors(cors -> cors.configurationSource(corsConfigurationSource))
        .addFilterBefore(
            new CorrelationAndHeaderSanitizationFilter(),
            SecurityWebFiltersOrder.HTTP_HEADERS_WRITER)
        .addFilterBefore(
            new AuthRateLimitWebFilter(redisTemplate, properties),
            SecurityWebFiltersOrder.AUTHENTICATION)
        .addFilterBefore(
            new CsrfDoubleSubmitWebFilter(properties), SecurityWebFiltersOrder.AUTHENTICATION)
        .addFilterAfter(
            new RedisDenylistWebFilter(redisTemplate), SecurityWebFiltersOrder.AUTHENTICATION)
        .authorizeExchange(
            exchanges ->
                exchanges
                    .pathMatchers("/actuator/health/**")
                    .permitAll()
                    .pathMatchers(HttpMethod.GET, "/api/v1/public/**")
                    .permitAll()
                    .pathMatchers(
                        HttpMethod.POST,
                        "/api/v1/auth/customers/lookup",
                        "/api/v1/auth/recovery",
                        "/api/v1/auth/identity/verify",
                        "/api/v1/auth/register",
                        "/api/v1/auth/login",
                        "/api/v1/auth/refresh")
                    .permitAll()
                    .pathMatchers("/api/v1/auth/me", "/api/v1/auth/logout")
                    .authenticated()
                    .pathMatchers("/api/v1/citizen/**")
                    .hasRole("CITIZEN")
                    .pathMatchers("/api/v1/crew/**")
                    .hasRole("CREW")
                    .pathMatchers("/api/v1/operator/**")
                    .hasAnyRole("OPERATOR", "ADMIN")
                    .pathMatchers("/api/v1/admin/**")
                    .hasRole("ADMIN")
                    .anyExchange()
                    .denyAll())
        .exceptionHandling(
            errors ->
                errors
                    .authenticationEntryPoint(
                        (exchange, ex) -> {
                          log.warn(
                              "event=AUTH_UNAUTHENTICATED method={} path={} correlationId={}",
                              exchange.getRequest().getMethod(),
                              exchange.getRequest().getURI().getPath(),
                              exchange.getAttributeOrDefault(
                                  CorrelationAndHeaderSanitizationFilter.CORRELATION_ATTRIBUTE,
                                  "unknown"));
                          exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                          return exchange.getResponse().setComplete();
                        })
                    .accessDeniedHandler(
                        (exchange, ex) -> {
                          log.warn(
                              "event=ACCESS_DENIED method={} path={} correlationId={}",
                              exchange.getRequest().getMethod(),
                              exchange.getRequest().getURI().getPath(),
                              exchange.getAttributeOrDefault(
                                  CorrelationAndHeaderSanitizationFilter.CORRELATION_ATTRIBUTE,
                                  "unknown"));
                          exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
                          return exchange.getResponse().setComplete();
                        }))
        .oauth2ResourceServer(
            oauth2 ->
                oauth2
                    .bearerTokenConverter(cookieBearerTokenConverter(properties.accessCookieName()))
                    .jwt(
                        jwt ->
                            jwt.jwtDecoder(jwtDecoder)
                                .jwtAuthenticationConverter(jwtAuthenticationConverter())))
        .build();
  }

  private static ReactiveJwtAuthenticationConverter jwtAuthenticationConverter() {
    ReactiveJwtAuthenticationConverter converter = new ReactiveJwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(
        jwt -> {
          List<String> roles = jwt.getClaimAsStringList("roles");
          if (roles == null) {
            return Flux.empty();
          }
          return Flux.fromIterable(roles)
              .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role));
        });
    return converter;
  }

  private static ServerAuthenticationConverter cookieBearerTokenConverter(String cookieName) {
    return exchange -> {
      HttpCookie cookie = exchange.getRequest().getCookies().getFirst(cookieName);
      if (cookie == null || cookie.getValue().isBlank()) {
        return Mono.empty();
      }
      return Mono.just(new BearerTokenAuthenticationToken(cookie.getValue()));
    };
  }

  @Bean
  public ReactiveJwtDecoder reactiveJwtDecoder(GatewayProperties properties) {
    RSAPublicKey publicKey = loadPublicKey(Path.of(properties.jwtPublicKeyPath()));
    NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder.withPublicKey(publicKey).build();
    OAuth2TokenValidator<Jwt> issuerValidator =
        JwtValidators.createDefaultWithIssuer(properties.jwtIssuer());
    OAuth2TokenValidator<Jwt> audienceValidator =
        jwt -> {
          List<String> audiences = jwt.getAudience();
          if (audiences != null && audiences.contains(properties.jwtAudience())) {
            return OAuth2TokenValidatorResult.success();
          }
          return OAuth2TokenValidatorResult.failure(
              new OAuth2Error("invalid_audience", "Token audience mismatch", null));
        };
    OAuth2TokenValidator<Jwt> typeValidator =
        jwt -> {
          if ("access".equals(jwt.getClaimAsString("typ"))) {
            return OAuth2TokenValidatorResult.success();
          }
          return OAuth2TokenValidatorResult.failure(
              new OAuth2Error("invalid_token_type", "Expected access token", null));
        };
    decoder.setJwtValidator(
        new DelegatingOAuth2TokenValidator<>(issuerValidator, audienceValidator, typeValidator));
    return decoder;
  }

  @Bean
  public CorsConfigurationSource corsConfigurationSource(GatewayProperties properties) {
    CorsConfiguration config = new CorsConfiguration();
    config.setAllowedOrigins(properties.corsAllowedOrigins());
    config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    config.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN", "X-Correlation-Id"));
    config.setAllowCredentials(true);
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/api/**", config);
    return source;
  }

  public static RSAPublicKey loadPublicKey(Path pemPath) {
    try {
      String pem = Files.readString(pemPath);
      String stripped =
          pem.replace("-----BEGIN PUBLIC KEY-----", "")
              .replace("-----END PUBLIC KEY-----", "")
              .replaceAll("\\s", "");
      byte[] decoded = Base64.getDecoder().decode(stripped);
      return (RSAPublicKey)
          KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(decoded));
    } catch (IOException | java.security.GeneralSecurityException ex) {
      throw new IllegalStateException("Failed to load JWT RSA public key from " + pemPath, ex);
    }
  }
}
