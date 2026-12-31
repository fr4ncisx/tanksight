package ar.gob.santotome.tanksight.realtime.infrastructure.config;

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
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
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
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Configuration
@EnableWebFluxSecurity
public class RealtimeSecurityConfig {

  private static final Logger log = LoggerFactory.getLogger(RealtimeSecurityConfig.class);

  @Bean
  public SecurityWebFilterChain securityWebFilterChain(
      ServerHttpSecurity http, RealtimeProperties properties, ReactiveJwtDecoder jwtDecoder) {
    return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
        .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
        .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
        .authorizeExchange(
            exchanges ->
                exchanges
                    .pathMatchers("/actuator/health/**")
                    .permitAll()
                    .pathMatchers(HttpMethod.GET, "/api/v1/public/**")
                    .permitAll()
                    .pathMatchers("/api/v1/operator/**")
                    .hasAnyRole("OPERATOR", "ADMIN")
                    .anyExchange()
                    .denyAll())
        .exceptionHandling(
            errors ->
                errors
                    .authenticationEntryPoint(
                        (exchange, ex) -> {
                          log.warn(
                              "event=AUTH_UNAUTHENTICATED method={} path={}",
                              exchange.getRequest().getMethod(),
                              exchange.getRequest().getURI().getPath());
                          exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                          return exchange.getResponse().setComplete();
                        })
                    .accessDeniedHandler(
                        (exchange, ex) -> {
                          log.warn(
                              "event=ACCESS_DENIED method={} path={}",
                              exchange.getRequest().getMethod(),
                              exchange.getRequest().getURI().getPath());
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
  public ReactiveJwtDecoder reactiveJwtDecoder(RealtimeProperties properties) {
    RSAPublicKey publicKey = loadPublicKey(Path.of(properties.jwtPublicKeyPath()));
    NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder.withPublicKey(publicKey).build();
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
