package com.skilltrack.model;

import com.skilltrack.util.ValidationException;
import java.time.LocalDateTime;
import java.util.Optional;

public record Defi(
    long id,
    long userId,
    Optional<Long> objectifId,
    String titre,
    String description,
    String categorie,
    String motifAbandon,
    DefiStatut statut,
    int difficulte,
    LocalDateTime dateCreation,
    Optional<LocalDateTime> dateResolution,
    LocalDateTime dateMaj) {
  public Defi {
    if (titre == null || titre.isBlank())
      throw new ValidationException("validation.title.required");
  }

  public static Builder builder() {
    return new Builder();
  }

  public Defi withId(long newId) {
    return new Defi(
        newId,
        userId,
        objectifId,
        titre,
        description,
        categorie,
        motifAbandon,
        statut,
        difficulte,
        dateCreation,
        dateResolution,
        dateMaj);
  }

  public static final class Builder {
    private long id, userId;
    private Optional<Long> objectifId = Optional.empty();
    private String titre = "", description = "", categorie = "", motifAbandon = "";
    private DefiStatut statut = DefiStatut.OUVERT;
    private int difficulte = 1;
    private LocalDateTime dateCreation = LocalDateTime.now();
    private Optional<LocalDateTime> dateResolution = Optional.empty();
    private LocalDateTime dateMaj = dateCreation;

    public Builder id(long value) {
      id = value;
      return this;
    }

    public Builder userId(long value) {
      userId = value;
      return this;
    }

    public Builder objectifId(Long value) {
      objectifId = Optional.ofNullable(value);
      return this;
    }

    public Builder titre(String value) {
      titre = value;
      return this;
    }

    public Builder description(String value) {
      description = value;
      return this;
    }

    public Builder categorie(String value) {
      categorie = value;
      return this;
    }

    public Builder motifAbandon(String value) {
      motifAbandon = value;
      return this;
    }

    public Builder statut(DefiStatut value) {
      statut = value;
      return this;
    }

    public Builder difficulte(int value) {
      difficulte = value;
      return this;
    }

    public Builder dateCreation(LocalDateTime value) {
      dateCreation = value;
      return this;
    }

    public Builder dateResolution(LocalDateTime value) {
      dateResolution = Optional.ofNullable(value);
      return this;
    }

    public Builder dateMaj(LocalDateTime value) {
      dateMaj = value;
      return this;
    }

    public Defi build() {
      return new Defi(
          id,
          userId,
          objectifId,
          titre,
          description,
          categorie,
          motifAbandon,
          statut,
          difficulte,
          dateCreation,
          dateResolution,
          dateMaj);
    }
  }
}
