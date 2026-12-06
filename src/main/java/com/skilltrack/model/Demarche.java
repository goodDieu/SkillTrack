package com.skilltrack.model;

import com.skilltrack.util.ValidationException;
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
      throw new ValidationException("validation.description.required");
  }
}
