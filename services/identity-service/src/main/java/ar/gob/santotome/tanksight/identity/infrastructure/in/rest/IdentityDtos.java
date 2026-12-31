package ar.gob.santotome.tanksight.identity.infrastructure.in.rest;

import ar.gob.santotome.tanksight.identity.application.query.UserSummaryView;
import ar.gob.santotome.tanksight.identity.domain.model.ConnectionType;
import ar.gob.santotome.tanksight.identity.domain.model.ContactChannel;
import ar.gob.santotome.tanksight.identity.domain.model.CustomerProfile;
import ar.gob.santotome.tanksight.identity.domain.model.Role;
import ar.gob.santotome.tanksight.identity.domain.model.SupplyRelationship;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class IdentityDtos {

  private IdentityDtos() {}

  public record CustomerLookupRequest(
      @NotBlank @Size(min = 4, max = 32) String customerNumber) {}

  public record CustomerLookupResponse(
      String status,
      String firstName,
      String lastName,
      String dni,
      String streetName,
      String streetNumber,
      String sectorCode) {}

  public record AccountRecoveryRequest(@NotBlank @Size(min = 3, max = 160) String identifier) {}

  public record AccountRecoveryResponse(String status) {}

  public record VerifyIdentityRequest(
      @Pattern(regexp = "^[0-9]{7,8}$") String dni,
      @Size(min = 3, max = 120) String fullName,
      @NotNull LocalDate birthDate,
      @Size(max = 32) String customerNumber,
      Boolean provisional) {}

  public record VerifyIdentityResponse(String verificationToken, Instant expiresAt) {}

  public record RegisterCitizenRequest(
      @NotBlank @Size(min = 16, max = 128) String verificationToken,
      @NotBlank @Email @Size(max = 160) String email,
      @NotBlank @Size(min = 10, max = 128) String password,
      @Size(max = 80) String firstName,
      @Size(max = 80) String lastName,
      @NotBlank @Size(min = 8, max = 32) String phone,
      @NotNull ContactChannel preferredContactChannel,
      @Size(max = 120) String streetName,
      @Size(max = 20) String streetNumber,
      @Size(max = 40) String apartment,
      @Size(max = 64) String sectorCode,
      @NotNull SupplyRelationship supplyRelationship,
      @NotNull ConnectionType connectionType,
      @AssertTrue boolean termsAccepted,
      @AssertTrue boolean truthDeclared,
      boolean alertsOptIn,
      Boolean useVerifiedProfile) {}

  public record LoginRequest(
      @NotBlank @Size(min = 3, max = 160) String identifier,
      @NotBlank @Size(min = 1, max = 128) String password) {}

  public record UserSummaryResponse(
      UUID id,
      String email,
      String fullName,
      List<String> roles,
      String customerNumber,
      String address,
      String zoneCode,
      boolean enabled,
      String verificationStatus) {

    public static UserSummaryResponse from(UserSummaryView view) {
      return new UserSummaryResponse(
          view.id(),
          view.email(),
          view.fullName(),
          view.roles().stream().map(Role::name).sorted().toList(),
          view.customerNumber(),
          view.address(),
          view.zoneCode(),
          view.enabled(),
          view.verificationStatus());
    }
  }

  public record CreateInternalUserRequest(
      @NotBlank @Email @Size(max = 160) String email,
      @NotBlank @Size(min = 3, max = 120) String fullName,
      @NotBlank @Size(min = 10, max = 128) String password,
      @NotEmpty Set<Role> roles) {}

  public record UpdateUserRequest(
      @Size(min = 3, max = 120) String fullName, Set<Role> roles, Boolean enabled) {}

  public record UpsertCustomerRequest(
      @NotBlank @Size(min = 4, max = 32) String customerNumber,
      @NotBlank @Pattern(regexp = "^[0-9]{7,8}$") String dni,
      @NotBlank @Size(min = 3, max = 120) String fullName,
      @NotBlank @Size(min = 4, max = 200) String address,
      @NotBlank @Size(min = 2, max = 64) String zoneCode,
      boolean active) {}

  public record CustomerResponse(
      String customerNumber,
      String dni,
      String fullName,
      String address,
      String zoneCode,
      boolean active) {

    public static CustomerResponse from(CustomerProfile profile) {
      return new CustomerResponse(
          profile.customerNumber(),
          profile.dni(),
          profile.fullName(),
          profile.address(),
          profile.zoneCode(),
          profile.active());
    }
  }

  public record PagedResponse<T>(List<T> items, int page, int size, long totalElements) {}

  public record CrewMemberResponse(UUID id, String fullName) {}
}
