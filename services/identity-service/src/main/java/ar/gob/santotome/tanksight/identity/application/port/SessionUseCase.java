package ar.gob.santotome.tanksight.identity.application.port;

import ar.gob.santotome.tanksight.identity.application.command.LoginCommand;
import ar.gob.santotome.tanksight.identity.application.query.AuthSessionView;
import ar.gob.santotome.tanksight.identity.application.query.UserSummaryView;
import java.time.Instant;
import java.util.UUID;

public interface SessionUseCase {

  AuthSessionView login(LoginCommand command);

  AuthSessionView refresh(String rawRefreshToken);

  void logout(String accessJti, Instant accessExpiresAt, String rawRefreshToken);

  UserSummaryView getCurrentUser(UUID userId);
}
