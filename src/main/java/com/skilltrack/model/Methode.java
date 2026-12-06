package com.skilltrack.model;

import com.skilltrack.util.ValidationException;
import java.time.LocalDateTime;
import java.util.Optional;

public record Methode(
    long id,
    long defiId,
    Optional<Long> demarcheId,
    String nom,
    String description,
    String snippet,
    String sources,
    boolean validee,
    LocalDateTime dateCreation,
    LocalDateTime dateMaj) {
  public Methode {
    if (nom == null || nom.isBlank()) throw new ValidationException("validation.name.required");
  }
}
