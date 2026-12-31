package ar.gob.santotome.tanksight.identity.infrastructure.out.persistence;

import ar.gob.santotome.tanksight.identity.domain.model.CitizenRegistrationProfile;
import ar.gob.santotome.tanksight.identity.domain.model.ConnectionType;
import ar.gob.santotome.tanksight.identity.domain.model.ContactChannel;
import ar.gob.santotome.tanksight.identity.domain.model.Role;
import ar.gob.santotome.tanksight.identity.domain.model.SupplyRelationship;
import ar.gob.santotome.tanksight.identity.domain.model.User;
import ar.gob.santotome.tanksight.identity.domain.model.UserId;
import ar.gob.santotome.tanksight.identity.domain.port.UserRepositoryPort;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcUserRepositoryAdapter implements UserRepositoryPort {

  private static final String USER_COLUMNS =
      """
      id, email, dni, customer_number, full_name, password_hash, enabled, created_at,
      first_name, last_name, birth_date, phone, preferred_contact_channel,
      street_name, street_number, apartment, sector_code,
      supply_relationship, connection_type, terms_accepted_at, truth_declared_at, alerts_opt_in,
      verification_status
      """;

  private final JdbcClient jdbcClient;

  public JdbcUserRepositoryAdapter(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  @Override
  public User save(User user) {
    CitizenRegistrationProfile profile = user.registrationProfile();
    var insert =
        jdbcClient
            .sql(
                """
                INSERT INTO users (
                  id, email, dni, customer_number, full_name, password_hash, enabled, created_at,
                  first_name, last_name, birth_date, phone, preferred_contact_channel,
                  street_name, street_number, apartment, sector_code,
                  supply_relationship, connection_type, terms_accepted_at, truth_declared_at, alerts_opt_in,
                  verification_status
                )
                VALUES (
                  :id, :email, :dni, :customerNumber, :fullName, :passwordHash, :enabled, :createdAt,
                  :firstName, :lastName, :birthDate, :phone, :preferredContactChannel,
                  :streetName, :streetNumber, :apartment, :sectorCode,
                  :supplyRelationship, :connectionType, :termsAcceptedAt, :truthDeclaredAt, :alertsOptIn,
                  :verificationStatus
                )
                ON CONFLICT (id) DO UPDATE
                SET full_name = EXCLUDED.full_name,
                    enabled = EXCLUDED.enabled
                """)
            .param("id", user.id().value())
            .param("email", user.email())
            .param("dni", user.dni())
            .param("customerNumber", user.customerNumber())
            .param("fullName", user.fullName())
            .param("passwordHash", user.passwordHash())
            .param("enabled", user.enabled())
            .param("createdAt", OffsetDateTime.ofInstant(user.createdAt(), ZoneOffset.UTC))
            .param("verificationStatus", user.verificationStatus());
    if (profile == null) {
      insert =
          insert
              .param("firstName", null)
              .param("lastName", null)
              .param("birthDate", null)
              .param("phone", null)
              .param("preferredContactChannel", null)
              .param("streetName", null)
              .param("streetNumber", null)
              .param("apartment", null)
              .param("sectorCode", null)
              .param("supplyRelationship", null)
              .param("connectionType", null)
              .param("termsAcceptedAt", null)
              .param("truthDeclaredAt", null)
              .param("alertsOptIn", false);
    } else {
      insert =
          insert
              .param("firstName", profile.firstName())
              .param("lastName", profile.lastName())
              .param("birthDate", Date.valueOf(profile.birthDate()))
              .param("phone", profile.phone())
              .param("preferredContactChannel", profile.preferredContactChannel().name())
              .param("streetName", profile.streetName())
              .param("streetNumber", profile.streetNumber())
              .param("apartment", profile.apartment())
              .param("sectorCode", profile.sectorCode())
              .param("supplyRelationship", profile.supplyRelationship().name())
              .param("connectionType", profile.connectionType().name())
              .param("termsAcceptedAt", OffsetDateTime.ofInstant(profile.termsAcceptedAt(), ZoneOffset.UTC))
              .param("truthDeclaredAt", OffsetDateTime.ofInstant(profile.truthDeclaredAt(), ZoneOffset.UTC))
              .param("alertsOptIn", profile.alertsOptIn());
    }
    insert.update();

    jdbcClient
        .sql("DELETE FROM user_roles WHERE user_id = :userId")
        .param("userId", user.id().value())
        .update();

    for (Role role : user.roles()) {
      jdbcClient
          .sql("INSERT INTO user_roles (user_id, role) VALUES (:userId, :role)")
          .param("userId", user.id().value())
          .param("role", role.name())
          .update();
    }
    return user;
  }

  @Override
  public Optional<User> findById(UserId id) {
    return jdbcClient
        .sql("SELECT " + USER_COLUMNS + " FROM users WHERE id = :id")
        .param("id", id.value())
        .query(JdbcUserRepositoryAdapter::mapRow)
        .optional()
        .map(this::hydrateSingle);
  }

  @Override
  public Optional<User> findByEmail(String email) {
    return jdbcClient
        .sql("SELECT " + USER_COLUMNS + " FROM users WHERE email = :email")
        .param("email", email)
        .query(JdbcUserRepositoryAdapter::mapRow)
        .optional()
        .map(this::hydrateSingle);
  }

  @Override
  public Optional<User> findByDni(String dni) {
    return jdbcClient
        .sql("SELECT " + USER_COLUMNS + " FROM users WHERE dni = :dni")
        .param("dni", dni)
        .query(JdbcUserRepositoryAdapter::mapRow)
        .optional()
        .map(this::hydrateSingle);
  }

  @Override
  public boolean existsByEmailOrDni(String email, String dni) {
    Long count =
        jdbcClient
            .sql("SELECT COUNT(*) FROM users WHERE email = :email OR dni = :dni")
            .param("email", email)
            .param("dni", dni)
            .query(Long.class)
            .single();
    return count > 0;
  }

  @Override
  public boolean existsByCustomerNumber(String customerNumber) {
    Long count =
        jdbcClient
            .sql("SELECT COUNT(*) FROM users WHERE UPPER(customer_number) = :customerNumber")
            .param("customerNumber", customerNumber)
            .query(Long.class)
            .single();
    return count > 0;
  }

  @Override
  public List<User> findPage(int page, int size) {
    List<UserRow> rows =
        jdbcClient
            .sql(
                "SELECT "
                    + USER_COLUMNS
                    + " FROM users ORDER BY created_at DESC LIMIT :limit OFFSET :offset")
            .param("limit", size)
            .param("offset", (long) page * size)
            .query(JdbcUserRepositoryAdapter::mapRow)
            .list();
    if (rows.isEmpty()) {
      return List.of();
    }
    List<UUID> ids = rows.stream().map(UserRow::id).toList();
    Map<UUID, Set<Role>> rolesByUser = new LinkedHashMap<>();
    jdbcClient
        .sql("SELECT user_id, role FROM user_roles WHERE user_id IN (:ids)")
        .param("ids", ids)
        .query(
            (rs, rowNum) -> {
              UUID uid = rs.getObject("user_id", UUID.class);
              Role role = Role.valueOf(rs.getString("role"));
              rolesByUser.computeIfAbsent(uid, k -> EnumSet.noneOf(Role.class)).add(role);
              return null;
            })
        .list();

    List<User> result = new ArrayList<>(rows.size());
    for (UserRow row : rows) {
      Set<Role> roles = rolesByUser.getOrDefault(row.id(), EnumSet.of(Role.CITIZEN));
      result.add(toDomain(row, roles));
    }
    return result;
  }

  @Override
  public long count() {
    return jdbcClient.sql("SELECT COUNT(*) FROM users").query(Long.class).single();
  }

  @Override
  public List<User> findEnabledByRole(Role role) {
    List<UserRow> rows =
        jdbcClient
            .sql(
                """
                SELECT u.id, u.email, u.dni, u.customer_number, u.full_name, u.password_hash,
                       u.enabled, u.created_at, u.first_name, u.last_name, u.birth_date, u.phone,
                       u.preferred_contact_channel, u.street_name, u.street_number, u.apartment,
                       u.sector_code, u.supply_relationship, u.connection_type, u.terms_accepted_at,
                       u.truth_declared_at, u.alerts_opt_in, u.verification_status
                FROM users u
                INNER JOIN user_roles r ON r.user_id = u.id
                WHERE u.enabled = TRUE AND r.role = :role
                ORDER BY u.full_name ASC
                """)
            .param("role", role.name())
            .query(JdbcUserRepositoryAdapter::mapRow)
            .list();
    return rows.stream().map(row -> toDomain(row, EnumSet.of(role))).toList();
  }

  private User hydrateSingle(UserRow row) {
    List<Role> roleList =
        jdbcClient
            .sql("SELECT role FROM user_roles WHERE user_id = :userId")
            .param("userId", row.id())
            .query((rs, rowNum) -> Role.valueOf(rs.getString("role")))
            .list();
    Set<Role> roles = roleList.isEmpty() ? EnumSet.of(Role.CITIZEN) : EnumSet.copyOf(roleList);
    return toDomain(row, roles);
  }

  private static User toDomain(UserRow row, Set<Role> roles) {
    return new User(
        new UserId(row.id()),
        row.email(),
        row.dni(),
        row.customerNumber(),
        row.fullName(),
        row.passwordHash(),
        roles,
        row.enabled(),
        row.createdAt(),
        row.registrationProfile(),
        row.verificationStatus());
  }

  private static UserRow mapRow(ResultSet rs, int rowNum) throws SQLException {
    String firstName = rs.getString("first_name");
    CitizenRegistrationProfile profile = null;
    if (firstName != null) {
      profile =
          new CitizenRegistrationProfile(
              firstName,
              rs.getString("last_name"),
              rs.getDate("birth_date").toLocalDate(),
              rs.getString("phone"),
              ContactChannel.valueOf(rs.getString("preferred_contact_channel")),
              rs.getString("street_name"),
              rs.getString("street_number"),
              rs.getString("apartment"),
              rs.getString("sector_code"),
              SupplyRelationship.valueOf(rs.getString("supply_relationship")),
              ConnectionType.valueOf(rs.getString("connection_type")),
              rs.getObject("terms_accepted_at", OffsetDateTime.class).toInstant(),
              rs.getObject("truth_declared_at", OffsetDateTime.class).toInstant(),
              rs.getBoolean("alerts_opt_in"));
    }
    return new UserRow(
        rs.getObject("id", UUID.class),
        rs.getString("email"),
        rs.getString("dni"),
        rs.getString("customer_number"),
        rs.getString("full_name"),
        rs.getString("password_hash"),
        rs.getBoolean("enabled"),
        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
        profile,
        rs.getString("verification_status"));
  }

  private record UserRow(
      UUID id,
      String email,
      String dni,
      String customerNumber,
      String fullName,
      String passwordHash,
      boolean enabled,
      Instant createdAt,
      CitizenRegistrationProfile registrationProfile,
      String verificationStatus) {}
}
