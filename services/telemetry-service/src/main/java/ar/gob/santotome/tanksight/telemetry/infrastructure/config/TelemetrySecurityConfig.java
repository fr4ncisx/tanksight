package ar.gob.santotome.tanksight.telemetry.infrastructure.config;

import jakarta.servlet.http.Cookie;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class TelemetrySecurityConfig {

  private static final Logger log = LoggerFactory.getLogger(TelemetrySecurityConfig.class);

  @Bean
  public SecurityFilterChain securityFilterChain(
      HttpSecurity http, TelemetryProperties properties, JwtDecoder accessJwtDecoder)
      throws Exception {
    return http.csrf(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .addFilterBefore(
            new InternalTokenAuthFilter(properties.internalServiceToken()),
            UsernamePasswordAuthenticationFilter.class)
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers("/actuator/health/**")
                    .permitAll()
                    .requestMatchers("/internal/v1/**")
                    .hasRole("INTERNAL")
                    .requestMatchers(HttpMethod.GET, "/api/v1/public/**")
                    .permitAll()
                    .requestMatchers("/api/v1/operator/**")
                    .hasAnyRole("OPERATOR", "ADMIN")
                    .anyRequest()
                    .denyAll())
        .exceptionHandling(
            errors ->
                errors
                    .authenticationEntryPoint(
                        (request, response, ex) -> {
                          log.warn(
                              "event=AUTH_UNAUTHENTICATED method={} path={}",
                              request.getMethod(),
                              request.getRequestURI());
                          response.setStatus(HttpStatus.UNAUTHORIZED.value());
                        })
                    .accessDeniedHandler(
                        (request, response, ex) -> {
                          log.warn(
                              "event=ACCESS_DENIED method={} path={}",
                              request.getMethod(),
                              request.getRequestURI());
                          response.setStatus(HttpStatus.FORBIDDEN.value());
                        }))
        .oauth2ResourceServer(
            oauth2 ->
                oauth2
                    .bearerTokenResolver(cookieBearerTokenResolver(properties.accessCookieName()))
                    .jwt(
                        jwt ->
                            jwt.decoder(accessJwtDecoder)
                                .jwtAuthenticationConverter(jwtAuthenticationConverter())))
        .build();
  }

  @Bean
  public JwtDecoder accessJwtDecoder(TelemetryProperties properties) {
    RSAPublicKey publicKey = loadPublicKey(Path.of(properties.jwtPublicKeyPath()));
    NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKey).build();
    OAuth2TokenValidator<Jwt> issuerValidator =
        JwtValidators.createDefaultWithIssuer(properties.jwtIssuer());
    OAuth2TokenValidator<Jwt> audienceValidator =
        jwt -> {
          List<String> aud = jwt.getAudience();
          if (aud != null && aud.contains(properties.jwtAudience())) {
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

  private static JwtAuthenticationConverter jwtAuthenticationConverter() {
    JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(TelemetrySecurityConfig::extractRoleAuthorities);
    return converter;
  }

  private static Collection<GrantedAuthority> extractRoleAuthorities(Jwt jwt) {
    List<String> roles = jwt.getClaimAsStringList("roles");
    if (roles == null) {
      return List.of();
    }
    return roles.stream()
        .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
        .toList();
  }

  private static BearerTokenResolver cookieBearerTokenResolver(String cookieName) {
    return request -> {
      Cookie[] cookies = request.getCookies();
      if (cookies == null) {
        return null;
      }
      return Arrays.stream(cookies)
          .filter(cookie -> cookieName.equals(cookie.getName()))
          .map(Cookie::getValue)
          .filter(value -> value != null && !value.isBlank())
          .findFirst()
          .orElse(null);
    };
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
