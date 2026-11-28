package com.skilltrack.model;

import java.time.LocalDateTime;

public record Demarche(
    long id,
    long defiId,
    String description,
    LocalDateTime date,
    DemarcheResultat resultat,
    String notes,
    Integer tempsPasseMin) {
  public Demarche {
    if (description == null || description.isBlank())
      throw new IllegalArgumentException("La description est obligatoire");
  }
}
