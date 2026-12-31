package ar.gob.santotome.tanksight.identity.application.port;

import ar.gob.santotome.tanksight.identity.application.command.CreateInternalUserCommand;
import ar.gob.santotome.tanksight.identity.application.command.UpdateUserCommand;
import ar.gob.santotome.tanksight.identity.application.command.UpsertCustomerCommand;
import ar.gob.santotome.tanksight.identity.application.query.CrewMemberView;
import ar.gob.santotome.tanksight.identity.application.query.PagedView;
import ar.gob.santotome.tanksight.identity.application.query.UserSummaryView;
import ar.gob.santotome.tanksight.identity.domain.model.CustomerProfile;
import java.util.List;
import java.util.UUID;

public interface AdminIdentityUseCase {

  PagedView<UserSummaryView> listUsers(int page, int size);

  List<CrewMemberView> listActiveCrews();

  UserSummaryView createInternalUser(CreateInternalUserCommand command);

  UserSummaryView updateUser(UpdateUserCommand command);

  PagedView<CustomerProfile> listCustomers(int page, int size);

  CustomerProfile upsertCustomer(UpsertCustomerCommand command);

  CustomerProfile getCustomerProfileByUserId(UUID userId);
}
