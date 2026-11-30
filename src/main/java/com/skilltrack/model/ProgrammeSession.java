package com.skilltrack.model;

import java.time.LocalDate;

/** Time spent on one programme day (accumulated time). */
public record ProgrammeSession(
    long id, long programmeId, int jour, LocalDate date, int minutes, String note) {
  public ProgrammeSession {
    if (jour < 1) throw new IllegalArgumentException("Le jour doit être positif");
    if (date == null) throw new IllegalArgumentException("La date est obligatoire");
    if (minutes < 1 || minutes > 1440)
      throw new IllegalArgumentException("La durée doit être comprise entre 1 et 1440 minutes");
  }
}
