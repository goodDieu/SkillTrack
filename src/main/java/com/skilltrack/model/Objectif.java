package com.skilltrack.model;

import com.skilltrack.util.ValidationException;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record Objectif(
    long id,
    long userId,
    String titre,
    String description,
    ObjectifType type,
    LocalDate dateDebut,
    java.time.LocalDateTime dateCible,
    ObjectifStatut statut,
    int priorite,
    String motifAbandon,
    LocalDateTime dateCreation,
    LocalDateTime dateMaj) {
  public Objectif {
    if (titre == null || titre.isBlank())
      throw new ValidationException("validation.title.required");
    if (dateCible.toLocalDate().isBefore(dateDebut))
      throw new ValidationException("validation.objective.deadline.beforeStart");
    if (statut == ObjectifStatut.ABANDONNÉ && (motifAbandon == null || motifAbandon.isBlank()))
      throw new ValidationException("validation.abandonReason.required");
  }
}
