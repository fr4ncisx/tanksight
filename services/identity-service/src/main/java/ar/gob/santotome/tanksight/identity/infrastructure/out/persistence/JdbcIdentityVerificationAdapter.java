package ar.gob.santotome.tanksight.identity.infrastructure.out.persistence;

import ar.gob.santotome.tanksight.identity.domain.model.IdentityVerification;
import ar.gob.santotome.tanksight.identity.domain.port.IdentityVerificationRepositoryPort;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcIdentityVerificationAdapter implements IdentityVerificationRepositoryPort {

  private final JdbcClient jdbcClient;

  public JdbcIdentityVerificationAdapter(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public void save(IdentityVerification v) {
    jdbcClient
        .sql(
            """
            INSERT INTO identity_verifications
              (id, dni, full_name, birth_date, customer_number, address, zone_code, token_hash, expires_at, consumed_at)
            VALUES
              (:id, :dni, :fullName, :birthDate, :customerNumber, :address, :zoneCode, :tokenHash, :expiresAt, :consumedAt)
            """)
        .param("id", v.id())
        .param("dni", v.dni())
        .param("fullName", v.fullName())
        .param("birthDate", v.birthDate())
        .param("customerNumber", v.customerNumber())
        .param("address", v.address())
        .param("zoneCode", v.zoneCode())
        .param("tokenHash", v.tokenHash())
        .param("expiresAt", OffsetDateTime.ofInstant(v.expiresAt(), ZoneOffset.UTC))
        .param(
            "consumedAt",
            v.consumedAt() == null ? null : OffsetDateTime.ofInstant(v.consumedAt(), ZoneOffset.UTC))
        .update();
  }

  @Override
  public Optional<IdentityVerification> consumeByTokenHash(String tokenHash, Instant now) {
    return jdbcClient
        .sql(
            """
            UPDATE identity_verifications
            SET consumed_at = :now
            WHERE token_hash = :tokenHash
              AND consumed_at IS NULL
              AND expires_at > :now
            RETURNING id, dni, full_name, birth_date, customer_number, address, zone_code, token_hash, expires_at, consumed_at
            """)
        .param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
        .param("tokenHash", tokenHash)
        .query(JdbcIdentityVerificationAdapter::mapRow)
        .optional();
  }

  private static IdentityVerification mapRow(ResultSet rs, int rowNum) throws SQLException {
    OffsetDateTime consumed = rs.getObject("consumed_at", OffsetDateTime.class);
    return new IdentityVerification(
        rs.getObject("id", UUID.class),
        rs.getString("dni"),
        rs.getString("full_name"),
        rs.getObject("birth_date", LocalDate.class),
        rs.getString("customer_number"),
        rs.getString("address"),
        rs.getString("zone_code"),
        rs.getString("token_hash"),
        rs.getObject("expires_at", OffsetDateTime.class).toInstant(),
        consumed == null ? null : consumed.toInstant());
  }
}
