package com.skilltrack.service;

import com.skilltrack.dao.MethodeDao;
import com.skilltrack.model.Methode;
import com.skilltrack.util.ValidationException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public final class MethodeService {
  private final MethodeDao dao;

  public MethodeService(MethodeDao dao) {
    this.dao = dao;
  }

  public Methode create(long userId, Methode methode) {
    validateUserId(userId);
    Methode normalized = validateAndNormalize(methode);
    return dao.create(userId, normalized);
  }

  public List<Methode> findAll(long userId) {
    validateUserId(userId);
    return dao.findAllForUser(userId);
  }

  public Optional<Methode> findById(long userId, long id) {
    validateUserId(userId);
    return dao.findById(userId, id);
  }

  public Methode update(long userId, Methode methode) {
    validateUserId(userId);
    Methode normalized = validateAndNormalize(methode);
    return dao.update(userId, normalized);
  }

  public boolean delete(long userId, long id) {
    validateUserId(userId);
    return dao.delete(userId, id);
  }

  private void validateUserId(long userId) {
    if (userId <= 0) throw new ValidationException("validation.profile.invalid");
  }

  private Methode validateAndNormalize(Methode methode) {
    if (methode == null) throw new ValidationException("validation.method.required");
    if (methode.defiId() <= 0) throw new ValidationException("validation.challenge.select");
    if (methode.nom() == null || methode.nom().isBlank())
      throw new ValidationException("validation.method.name.required");
    String nom = methode.nom().trim();
    String description = normalize(methode.description());
    String snippet = normalize(methode.snippet());
    String sources = normalize(methode.sources());
    if (nom.length() > 200) throw new ValidationException("validation.name.max200");
    if (description.length() > 10_000)
      throw new ValidationException("validation.description.max10000");
    if (snippet.length() > 20_000)
      throw new ValidationException("validation.method.excerpt.max20000");
    if (sources.length() > 10_000)
      throw new ValidationException("validation.method.sources.max10000");
    return new Methode(
        methode.id(),
        methode.defiId(),
        methode.demarcheId(),
        nom,
        description,
        snippet,
        sources,
        methode.validee(),
        methode.dateCreation(),
        LocalDateTime.now());
  }

  private String normalize(String value) {
    return value == null ? "" : value.trim();
  }
}
