package ar.gob.santotome.tanksight.telemetry.infrastructure.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public final class InternalTokenAuthFilter extends OncePerRequestFilter {

  public static final String HEADER_NAME = "X-Internal-Service-Token";
  private static final Logger log = LoggerFactory.getLogger(InternalTokenAuthFilter.class);

  private final byte[] expectedTokenBytes;

  public InternalTokenAuthFilter(String expectedToken) {
    this.expectedTokenBytes = expectedToken.getBytes(StandardCharsets.UTF_8);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    String path = request.getRequestURI();
    if (!path.startsWith("/internal/")) {
      filterChain.doFilter(request, response);
      return;
    }
    String provided = request.getHeader(HEADER_NAME);
    if (provided == null
        || !MessageDigest.isEqual(
            expectedTokenBytes, provided.getBytes(StandardCharsets.UTF_8))) {
      log.warn("event=INTERNAL_AUTH_REJECTED method={} path={}", request.getMethod(), path);
      response.setStatus(HttpStatus.UNAUTHORIZED.value());
      return;
    }
    UsernamePasswordAuthenticationToken auth =
        new UsernamePasswordAuthenticationToken(
            "internal-service", null, List.of(new SimpleGrantedAuthority("ROLE_INTERNAL")));
    SecurityContextHolder.getContext().setAuthentication(auth);
    filterChain.doFilter(request, response);
  }
}
