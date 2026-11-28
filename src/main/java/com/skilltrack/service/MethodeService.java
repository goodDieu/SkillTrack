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
    validate(methode);
    return dao.create(
        userId,
        new Methode(
            methode.id(),
            methode.defiId(),
            methode.demarcheId(),
            methode.nom().trim(),
            normalize(methode.description()),
            normalize(methode.snippet()),
            normalize(methode.sources()),
            methode.validee(),
            methode.dateCreation(),
            LocalDateTime.now()));
  }

  public List<Methode> findAll(long userId) {
    return dao.findAllForUser(userId);
  }

  public Optional<Methode> findById(long userId, long id) {
    validateUserId(userId);
    return dao.findById(userId, id);
  }

  public Methode update(long userId, Methode methode) {
    validateUserId(userId);
    validate(methode);
    return dao.update(
        userId,
        new Methode(
            methode.id(),
            methode.defiId(),
            methode.demarcheId(),
            methode.nom().trim(),
            normalize(methode.description()),
            normalize(methode.snippet()),
            normalize(methode.sources()),
            methode.validee(),
            methode.dateCreation(),
            LocalDateTime.now()));
  }

  public boolean delete(long userId, long id) {
    validateUserId(userId);
    return dao.delete(userId, id);
  }

  private void validateUserId(long userId) {
    if (userId <= 0) throw new ValidationException("Le profil est invalide");
  }

  private void validate(Methode methode) {
    if (methode == null) throw new ValidationException("La méthode est obligatoire");
    if (methode.defiId() <= 0) throw new ValidationException("Sélectionnez un défi");
    if (methode.nom() == null || methode.nom().isBlank())
      throw new ValidationException("Le nom de la méthode est obligatoire");
    if (methode.nom().trim().length() > 200)
      throw new ValidationException("Le nom ne doit pas dépasser 200 caractères");
    if (length(methode.description()) > 10_000)
      throw new ValidationException("La description ne doit pas dépasser 10 000 caractères");
    if (length(methode.snippet()) > 20_000)
      throw new ValidationException("L’extrait ne doit pas dépasser 20 000 caractères");
    if (length(methode.sources()) > 10_000)
      throw new ValidationException("Les sources ne doivent pas dépasser 10 000 caractères");
  }

  private int length(String value) {
    return value == null ? 0 : value.length();
  }

  private String normalize(String value) {
    return value == null ? "" : value.trim();
  }
}
