package ar.gob.santotome.tanksight.identity.application.query;

import ar.gob.santotome.tanksight.identity.domain.model.TokenPair;

public record AuthSessionView(UserSummaryView user, TokenPair tokens) {}
