package com.skilltrack.model;

public record Competence(long id, String nom, int niveauActuel, int niveauCible, String categorie) {
  public Competence {
    if (nom == null || nom.isBlank()) throw new IllegalArgumentException("Le nom est obligatoire");
  }
}
