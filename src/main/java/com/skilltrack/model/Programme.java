package com.skilltrack.model;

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
    if (type == null) throw new IllegalArgumentException("Le type est obligatoire");
    if (packId == null || packId.isBlank())
      throw new IllegalArgumentException("Le modèle est obligatoire");
    if (dateDebut == null) throw new IllegalArgumentException("La date de début est obligatoire");
    if (dureeJours < 1 || dureeJours > 366)
      throw new IllegalArgumentException("La durée doit être comprise entre 1 et 366 jours");
  }
}
