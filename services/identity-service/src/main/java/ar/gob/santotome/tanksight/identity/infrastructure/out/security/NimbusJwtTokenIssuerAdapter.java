package ar.gob.santotome.tanksight.identity.infrastructure.out.security;

import ar.gob.santotome.tanksight.identity.domain.model.Role;
import ar.gob.santotome.tanksight.identity.domain.model.TokenPair;
import ar.gob.santotome.tanksight.identity.domain.model.User;
import ar.gob.santotome.tanksight.identity.domain.model.VerifiedRefreshClaims;
import ar.gob.santotome.tanksight.identity.domain.port.TokenIssuerPort;
import ar.gob.santotome.tanksight.identity.infrastructure.config.IdentityProperties;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

@Component
public class NimbusJwtTokenIssuerAdapter implements TokenIssuerPort {

  private final IdentityProperties properties;
  private final Clock clock;
  private final RSAPublicKey publicKey;
  private final JwtEncoder jwtEncoder;
  private final JwtDecoder refreshJwtDecoder;
  private final JWKSet publicJwkSet;

  public NimbusJwtTokenIssuerAdapter(IdentityProperties properties, Clock clock) {
    this.properties = properties;
    this.clock = clock;
    this.publicKey = loadPublicKey(Path.of(properties.jwtPublicKeyPath()));
    RSAPrivateKey privateKey = loadPrivateKey(Path.of(properties.jwtPrivateKeyPath()));
    RSAKey signingKey =
        new RSAKey.Builder(publicKey)
            .privateKey(privateKey)
            .keyID(properties.jwtKeyId())
            .keyUse(KeyUse.SIGNATURE)
            .build();
    this.publicJwkSet = new JWKSet(signingKey.toPublicJWK());
    this.jwtEncoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(signingKey)));
    this.refreshJwtDecoder = buildRefreshDecoder(publicKey, properties);
  }

  public RSAPublicKey publicKey() {
    return publicKey;
  }

  public Map<String, Object> publicJwks() {
    return publicJwkSet.toJSONObject();
  }

  @Override
  public TokenPair issuePair(User user, String familyId) {
    Instant now = clock.instant();
    Instant accessExp = now.plusSeconds(properties.jwtAccessTtlSeconds());
    Instant refreshExp = now.plusSeconds(properties.jwtRefreshTtlSeconds());
    String accessJti = UUID.randomUUID().toString();
    String refreshJti = UUID.randomUUID().toString();
    List<String> roleNames = user.roles().stream().map(Role::name).sorted().toList();

    JwsHeader header =
        JwsHeader.with(SignatureAlgorithm.RS256).keyId(properties.jwtKeyId()).build();

    JwtClaimsSet accessClaims =
        JwtClaimsSet.builder()
            .id(accessJti)
            .issuer(properties.jwtIssuer())
            .audience(List.of(properties.jwtAudience()))
            .subject(user.id().value().toString())
            .issuedAt(now)
            .expiresAt(accessExp)
            .claim("roles", roleNames)
            .claim("typ", "access")
            .build();

    JwtClaimsSet refreshClaims =
        JwtClaimsSet.builder()
            .id(refreshJti)
            .issuer(properties.jwtIssuer())
            .audience(List.of(properties.jwtAudience()))
            .subject(user.id().value().toString())
            .issuedAt(now)
            .expiresAt(refreshExp)
            .claim("typ", "refresh")
            .claim("fam", familyId)
            .build();

    String accessToken =
        jwtEncoder.encode(JwtEncoderParameters.from(header, accessClaims)).getTokenValue();
    String refreshToken =
        jwtEncoder.encode(JwtEncoderParameters.from(header, refreshClaims)).getTokenValue();

    return new TokenPair(
        accessToken, accessJti, accessExp, refreshToken, refreshJti, familyId, refreshExp);
  }

  @Override
  public Optional<VerifiedRefreshClaims> parseAndVerifyRefreshToken(String rawRefreshToken) {
    try {
      Jwt jwt = refreshJwtDecoder.decode(rawRefreshToken);
      String fam = jwt.getClaimAsString("fam");
      if (fam == null
          || fam.isBlank()
          || jwt.getSubject() == null
          || jwt.getId() == null
          || jwt.getExpiresAt() == null) {
        return Optional.empty();
      }
      return Optional.of(
          new VerifiedRefreshClaims(
              UUID.fromString(jwt.getSubject()), fam, jwt.getId(), jwt.getExpiresAt()));
    } catch (JwtException | IllegalArgumentException ex) {
      return Optional.empty();
    }
  }

  private static JwtDecoder buildRefreshDecoder(
      RSAPublicKey publicKey, IdentityProperties properties) {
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
              new OAuth2Error("invalid_audience", "Audience mismatch", null));
        };
    OAuth2TokenValidator<Jwt> typeValidator =
        jwt -> {
          if ("refresh".equals(jwt.getClaimAsString("typ"))) {
            return OAuth2TokenValidatorResult.success();
          }
          return OAuth2TokenValidatorResult.failure(
              new OAuth2Error("invalid_token_type", "Expected refresh token", null));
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
    } catch (IOException | GeneralSecurityException ex) {
      throw new IllegalStateException("Failed to load JWT RSA public key from " + pemPath, ex);
    }
  }

  public static RSAPrivateKey loadPrivateKey(Path pemPath) {
    try {
      String pem = Files.readString(pemPath);
      String stripped =
          pem.replace("-----BEGIN PRIVATE KEY-----", "")
              .replace("-----END PRIVATE KEY-----", "")
              .replaceAll("\\s", "");
      byte[] decoded = Base64.getDecoder().decode(stripped);
      return (RSAPrivateKey)
          KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(decoded));
    } catch (IOException | GeneralSecurityException ex) {
      throw new IllegalStateException("Failed to load JWT RSA private key from " + pemPath, ex);
    }
  }
}
