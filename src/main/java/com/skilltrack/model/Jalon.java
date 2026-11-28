package com.skilltrack.model;

import java.time.LocalDate;
import java.util.Optional;

public record Jalon(
    long id,
    long objectifId,
    String libelle,
    boolean fait,
    Optional<LocalDate> dateFait,
    int ordre) {}
