package ar.gob.santotome.tanksight.identity.application.query;

import java.util.List;

public record PagedView<T>(List<T> items, int page, int size, long totalElements) {}
