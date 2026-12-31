package ar.gob.santotome.tanksight.identity.domain.model;

import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

public final class User {

  private final UserId id;
  private final String email;
  private final String dni;
  private final String customerNumber;
  private String fullName;
  private final String passwordHash;
  private Set<Role> roles;
  private boolean enabled;
  private final Instant createdAt;
  private final CitizenRegistrationProfile registrationProfile;
  private final String verificationStatus;

  public User(
      UserId id,
      String email,
      String dni,
      String customerNumber,
      String fullName,
      String passwordHash,
      Set<Role> roles,
      boolean enabled,
      Instant createdAt) {
    this(
        id,
        email,
        dni,
        customerNumber,
        fullName,
        passwordHash,
        roles,
        enabled,
        createdAt,
        null,
        "VERIFIED");
  }

  public User(
      UserId id,
      String email,
      String dni,
      String customerNumber,
      String fullName,
      String passwordHash,
      Set<Role> roles,
      boolean enabled,
      Instant createdAt,
      CitizenRegistrationProfile registrationProfile) {
    this(
        id,
        email,
        dni,
        customerNumber,
        fullName,
        passwordHash,
        roles,
        enabled,
        createdAt,
        registrationProfile,
        "VERIFIED");
  }

  public User(
      UserId id,
      String email,
      String dni,
      String customerNumber,
      String fullName,
      String passwordHash,
      Set<Role> roles,
      boolean enabled,
      Instant createdAt,
      CitizenRegistrationProfile registrationProfile,
      String verificationStatus) {
    this.id = Objects.requireNonNull(id, "id is required");
    this.email = Objects.requireNonNull(email, "email is required");
    this.dni = dni;
    this.customerNumber = customerNumber;
    this.fullName = Objects.requireNonNull(fullName, "fullName is required");
    this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash is required");
    if (roles == null || roles.isEmpty()) {
      throw new IllegalArgumentException("At least one role is required");
    }
    this.roles = EnumSet.copyOf(roles);
    this.enabled = enabled;
    this.createdAt = Objects.requireNonNull(createdAt, "createdAt is required");
    this.registrationProfile = registrationProfile;
    this.verificationStatus = verificationStatus == null ? "VERIFIED" : verificationStatus;
  }

  public UserId id() {
    return id;
  }

  public String email() {
    return email;
  }

  public String dni() {
    return dni;
  }

  public String customerNumber() {
    return customerNumber;
  }

  public String fullName() {
    return fullName;
  }

  public String passwordHash() {
    return passwordHash;
  }

  public Set<Role> roles() {
    return Collections.unmodifiableSet(roles);
  }

  public boolean enabled() {
    return enabled;
  }

  public Instant createdAt() {
    return createdAt;
  }

  public CitizenRegistrationProfile registrationProfile() {
    return registrationProfile;
  }

  public String verificationStatus() {
    return verificationStatus;
  }

  public void updateProfile(String newFullName, Set<Role> newRoles, Boolean newEnabled) {
    if (newFullName != null && !newFullName.isBlank()) {
      this.fullName = newFullName.trim();
    }
    if (newRoles != null && !newRoles.isEmpty()) {
      this.roles = EnumSet.copyOf(newRoles);
    }
    if (newEnabled != null) {
      this.enabled = newEnabled;
    }
  }
}
