package com.skilltrack.model;

import com.skilltrack.util.ValidationException;

public record Competence(long id, String nom, int niveauActuel, int niveauCible, String categorie) {
  public Competence {
    if (nom == null || nom.isBlank()) throw new ValidationException("validation.name.required");
  }
}
