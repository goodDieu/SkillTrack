package com.skilltrack.model;

import com.skilltrack.util.ValidationException;
import java.time.LocalDate;

/** Time spent on one programme day (accumulated time). */
public record ProgrammeSession(
    long id, long programmeId, int jour, LocalDate date, int minutes, String note) {
  public ProgrammeSession {
    if (jour < 1) throw new ValidationException("validation.programme.day.positive");
    if (date == null) throw new ValidationException("validation.date.required");
    if (minutes < 1 || minutes > 1440)
      throw new ValidationException("validation.session.duration.range");
  }
}
