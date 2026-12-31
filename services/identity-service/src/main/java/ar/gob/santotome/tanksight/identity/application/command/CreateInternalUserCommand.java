package ar.gob.santotome.tanksight.identity.application.command;

import ar.gob.santotome.tanksight.identity.domain.model.Role;
import java.util.Set;

public record CreateInternalUserCommand(
    String email, String fullName, String password, Set<Role> roles) {}
