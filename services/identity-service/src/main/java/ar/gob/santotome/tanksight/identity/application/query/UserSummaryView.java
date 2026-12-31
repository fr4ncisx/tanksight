package ar.gob.santotome.tanksight.identity.application.query;

import ar.gob.santotome.tanksight.identity.domain.model.Role;
import java.util.Set;
import java.util.UUID;

public record UserSummaryView(
    UUID id,
    String email,
    String fullName,
    Set<Role> roles,
    String customerNumber,
    String address,
    String zoneCode,
    boolean enabled,
    String verificationStatus) {}
