package ar.gob.santotome.tanksight.identity.infrastructure.out.persistence;

import ar.gob.santotome.tanksight.identity.domain.model.CustomerProfile;
import ar.gob.santotome.tanksight.identity.domain.port.CustomerRegistryPort;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcCustomerRegistryAdapter implements CustomerRegistryPort {

  private final JdbcClient jdbcClient;

  public JdbcCustomerRegistryAdapter(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public Optional<CustomerProfile> findByCustomerNumber(String customerNumber) {
    return jdbcClient
        .sql(
            """
            SELECT customer_number, dni, full_name, address, zone_code, active
            FROM customer_registry
            WHERE customer_number = :customerNumber
            """)
        .param("customerNumber", customerNumber)
        .query(JdbcCustomerRegistryAdapter::mapRow)
        .optional();
  }

  @Override
  public List<CustomerProfile> findPage(int page, int size) {
    return jdbcClient
        .sql(
            """
            SELECT customer_number, dni, full_name, address, zone_code, active
            FROM customer_registry
            ORDER BY customer_number ASC
            LIMIT :limit OFFSET :offset
            """)
        .param("limit", size)
        .param("offset", (long) page * size)
        .query(JdbcCustomerRegistryAdapter::mapRow)
        .list();
  }

  @Override
  public long count() {
    return jdbcClient.sql("SELECT COUNT(*) FROM customer_registry").query(Long.class).single();
  }

  @Override
  public CustomerProfile upsert(CustomerProfile profile) {
    jdbcClient
        .sql(
            """
            INSERT INTO customer_registry (customer_number, dni, full_name, address, zone_code, active)
            VALUES (:customerNumber, :dni, :fullName, :address, :zoneCode, :active)
            ON CONFLICT (customer_number) DO UPDATE
            SET dni = EXCLUDED.dni,
                full_name = EXCLUDED.full_name,
                address = EXCLUDED.address,
                zone_code = EXCLUDED.zone_code,
                active = EXCLUDED.active
            """)
        .param("customerNumber", profile.customerNumber())
        .param("dni", profile.dni())
        .param("fullName", profile.fullName())
        .param("address", profile.address())
        .param("zoneCode", profile.zoneCode())
        .param("active", profile.active())
        .update();
    return profile;
  }

  private static CustomerProfile mapRow(ResultSet rs, int rowNum) throws SQLException {
    return new CustomerProfile(
        rs.getString("customer_number"),
        rs.getString("dni"),
        rs.getString("full_name"),
        rs.getString("address"),
        rs.getString("zone_code"),
        rs.getBoolean("active"));
  }
}
