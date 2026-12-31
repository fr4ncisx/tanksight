package ar.gob.santotome.tanksight.identity.infrastructure.config;

import ar.gob.santotome.tanksight.identity.domain.port.RefreshTokenStorePort;
import ar.gob.santotome.tanksight.identity.infrastructure.out.security.NimbusJwtTokenIssuerAdapter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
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
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
@EnableWebSecurity
public class IdentitySecurityConfig {

  private static final Logger log = LoggerFactory.getLogger(IdentitySecurityConfig.class);
  private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");
  private static final Set<String> CSRF_EXEMPT_PATHS =
      Set.of(
          "/api/v1/auth/customers/lookup",
          "/api/v1/auth/recovery",
          "/api/v1/auth/identity/verify",
          "/api/v1/auth/register",
          "/api/v1/auth/login");

  @Bean
  public SecurityFilterChain securityFilterChain(
      HttpSecurity http, IdentityProperties properties, JwtDecoder accessJwtDecoder)
      throws Exception {
    return http.csrf(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .addFilterBefore(
            new InternalTokenAuthFilter(properties.internalServiceToken()),
            UsernamePasswordAuthenticationFilter.class)
        .addFilterBefore(
            csrfDoubleSubmitFilter(properties), UsernamePasswordAuthenticationFilter.class)
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers("/actuator/health/**")
                    .permitAll()
                    .requestMatchers("/internal/v1/**")
                    .hasRole("INTERNAL")
                    .requestMatchers(
                        HttpMethod.POST,
                        "/api/v1/auth/customers/lookup",
                        "/api/v1/auth/recovery",
                        "/api/v1/auth/identity/verify",
                        "/api/v1/auth/register",
                        "/api/v1/auth/login",
                        "/api/v1/auth/refresh")
                    .permitAll()
                    .requestMatchers("/api/v1/auth/me", "/api/v1/auth/logout")
                    .authenticated()
                    .requestMatchers(HttpMethod.GET, "/api/v1/operator/crews")
                    .hasAnyRole("OPERATOR", "ADMIN")
                    .requestMatchers("/api/v1/admin/**")
                    .hasRole("ADMIN")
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
  public JwtDecoder accessJwtDecoder(
      IdentityProperties properties,
      NimbusJwtTokenIssuerAdapter tokenIssuerAdapter,
      RefreshTokenStorePort refreshTokenStore) {
    NimbusJwtDecoder decoder =
        NimbusJwtDecoder.withPublicKey(tokenIssuerAdapter.publicKey()).build();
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
    OAuth2TokenValidator<Jwt> denylistValidator =
        jwt -> {
          String jti = jwt.getId();
          if (jti != null && refreshTokenStore.isAccessRevoked(jti)) {
            return OAuth2TokenValidatorResult.failure(
                new OAuth2Error("token_revoked", "Access token revoked", null));
          }
          return OAuth2TokenValidatorResult.success();
        };
    decoder.setJwtValidator(
        new DelegatingOAuth2TokenValidator<>(
            issuerValidator, audienceValidator, typeValidator, denylistValidator));
    return decoder;
  }

  private static JwtAuthenticationConverter jwtAuthenticationConverter() {
    JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(IdentitySecurityConfig::extractRoleAuthorities);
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

  private static OncePerRequestFilter csrfDoubleSubmitFilter(IdentityProperties properties) {
    return new OncePerRequestFilter() {
      @Override
      protected void doFilterInternal(
          HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
          throws ServletException, IOException {
        String method = request.getMethod();
        String path = request.getRequestURI();
        if (SAFE_METHODS.contains(method)
            || CSRF_EXEMPT_PATHS.contains(path)
            || !path.startsWith("/api/")) {
          filterChain.doFilter(request, response);
          return;
        }
        String cookieToken = null;
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
          for (Cookie cookie : cookies) {
            if (properties.csrfCookieName().equals(cookie.getName())) {
              cookieToken = cookie.getValue();
              break;
            }
          }
        }
        String headerToken = request.getHeader("X-XSRF-TOKEN");
        if (cookieToken == null
            || cookieToken.isBlank()
            || headerToken == null
            || !cookieToken.equals(headerToken)) {
          log.warn("event=CSRF_REJECTED method={} path={}", method, path);
          response.setStatus(HttpStatus.FORBIDDEN.value());
          return;
        }
        filterChain.doFilter(request, response);
      }
    };
  }
}
