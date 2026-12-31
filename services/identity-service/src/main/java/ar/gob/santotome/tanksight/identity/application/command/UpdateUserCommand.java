package ar.gob.santotome.tanksight.identity.application.command;

import ar.gob.santotome.tanksight.identity.domain.model.Role;
import java.util.Set;
import java.util.UUID;

public record UpdateUserCommand(
    UUID userId, String fullName, Set<Role> roles, Boolean enabled) {}
