package ar.gob.santotome.tanksight.identity.application.usecase;

import ar.gob.santotome.tanksight.identity.application.query.UserSummaryView;
import ar.gob.santotome.tanksight.identity.domain.model.CustomerProfile;
import ar.gob.santotome.tanksight.identity.domain.model.User;

final class UserSummaryMapper {

  private UserSummaryMapper() {}

  static UserSummaryView toView(User user) {
    return toView(user, null);
  }

  static UserSummaryView toView(User user, CustomerProfile profile) {
    return new UserSummaryView(
        user.id().value(),
        user.email(),
        user.fullName(),
        user.roles(),
        user.customerNumber(),
        profile == null ? null : profile.address(),
        profile == null ? null : profile.zoneCode(),
        user.enabled(),
        user.verificationStatus());
  }
}
