package ar.gob.santotome.tanksight.identity.application.port;

import ar.gob.santotome.tanksight.identity.application.command.RegisterCitizenCommand;
import ar.gob.santotome.tanksight.identity.application.command.VerifyIdentityCommand;
import ar.gob.santotome.tanksight.identity.application.query.CustomerLookupView;
import ar.gob.santotome.tanksight.identity.application.query.UserSummaryView;
import ar.gob.santotome.tanksight.identity.application.query.VerificationResultView;

public interface RegisterCitizenUseCase {

  CustomerLookupView lookupCustomer(String customerNumber);

  VerificationResultView verifyIdentity(VerifyIdentityCommand command);

  UserSummaryView register(RegisterCitizenCommand command);
}
