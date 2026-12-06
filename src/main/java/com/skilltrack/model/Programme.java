package com.skilltrack.model;

import com.skilltrack.util.ValidationException;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** A guided programme, backed by an {@link Objectif} whose milestones are the programme days. */
public record Programme(
    long id,
    long userId,
    long objectifId,
    ProgrammeType type,
    String packId,
    LocalDate dateDebut,
    int dureeJours,
    LocalDateTime dateMaj) {
  public Programme {
    if (type == null) throw new ValidationException("validation.type.required");
    if (packId == null || packId.isBlank())
      throw new ValidationException("validation.programme.template.required");
    if (dateDebut == null) throw new ValidationException("validation.startDate.required");
    if (dureeJours < 1 || dureeJours > 366)
      throw new ValidationException("validation.programme.duration.range");
  }
}
