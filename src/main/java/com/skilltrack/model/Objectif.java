package com.skilltrack.model;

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
      throw new IllegalArgumentException("Le titre est obligatoire");
    if (dateCible.toLocalDate().isBefore(dateDebut))
      throw new IllegalArgumentException("Date cible antérieure à la date de début");
    if (statut == ObjectifStatut.ABANDONNÉ && (motifAbandon == null || motifAbandon.isBlank()))
      throw new IllegalArgumentException("Un motif d'abandon est obligatoire");
  }
}
