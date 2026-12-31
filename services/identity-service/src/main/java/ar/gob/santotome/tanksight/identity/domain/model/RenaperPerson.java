package ar.gob.santotome.tanksight.identity.domain.model;

import java.time.LocalDate;

public record RenaperPerson(String dni, String fullName, LocalDate birthDate, boolean alive) {}
