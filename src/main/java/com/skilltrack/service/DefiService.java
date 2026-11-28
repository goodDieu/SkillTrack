package com.skilltrack.service;

import com.skilltrack.dao.DefiDao;
import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import com.skilltrack.util.ValidationException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Business rules for learning challenges. */
public final class DefiService {
  public static final int MAX_TITLE_LENGTH = 300;
  public static final int MAX_DESCRIPTION_LENGTH = 10_000;
  public static final int MAX_ABANDON_REASON_LENGTH = 500;
  private static final int MIN_DIFFICULTY = 1;
  private static final int MAX_DIFFICULTY = 5;
  private final DefiDao dao;

  public DefiService(DefiDao dao) {
    this.dao = dao;
  }

  public Defi create(Defi defi) {
    validate(defi);
    return dao.create(defi);
  }

  public Optional<Defi> findById(long userId, long id) {
    requireUserId(userId);
    return dao.findById(userId, id);
  }

  public List<Defi> findAll(long userId) {
    requireUserId(userId);
    return dao.findAllForUser(userId);
  }

  public Defi resolve(long userId, long id) {
    requireUserId(userId);
    Defi defi =
        dao.findById(userId, id).orElseThrow(() -> new ValidationException("Défi introuvable"));
    if (!dao.hasSuccessfulDemarche(userId, id))
      throw new ValidationException("Une résolution exige au moins une démarche réussie");
    return dao.update(
        new Defi(
            defi.id(),
            defi.userId(),
            defi.objectifId(),
            defi.titre(),
            defi.description(),
            defi.categorie(),
            defi.motifAbandon(),
            DefiStatut.RÉSOLU,
            defi.difficulte(),
            defi.dateCreation(),
            Optional.of(LocalDateTime.now()),
            LocalDateTime.now()));
  }

  public Defi abandon(long userId, long id, String motif) {
    requireUserId(userId);
    if (motif == null || motif.isBlank())
      throw new ValidationException("Un motif d'abandon est obligatoire");
    validateAbandonReason(motif);
    Defi defi =
        dao.findById(userId, id).orElseThrow(() -> new ValidationException("Défi introuvable"));
    return dao.update(
        new Defi(
            defi.id(),
            defi.userId(),
            defi.objectifId(),
            defi.titre(),
            defi.description(),
            defi.categorie(),
            motif.trim(),
            DefiStatut.ABANDONNÉ,
            defi.difficulte(),
            defi.dateCreation(),
            defi.dateResolution(),
            LocalDateTime.now()));
  }

  public Defi update(Defi defi) {
    validate(defi);
    if (defi.statut() == DefiStatut.RÉSOLU && !dao.hasSuccessfulDemarche(defi.userId(), defi.id()))
      throw new ValidationException("Une résolution exige au moins une démarche réussie");
    return dao.update(defi);
  }

  public boolean delete(long userId, long id) {
    requireUserId(userId);
    return dao.delete(userId, id);
  }

  private void validate(Defi defi) {
    if (defi == null) throw new ValidationException("Le défi est obligatoire");
    requireUserId(defi.userId());
    if (defi.titre() == null || defi.titre().isBlank())
      throw new ValidationException("Le titre est obligatoire");
    if (defi.titre().trim().length() > MAX_TITLE_LENGTH)
      throw new ValidationException("Le titre ne doit pas dépasser 300 caractères");
    if (defi.description() != null && defi.description().length() > MAX_DESCRIPTION_LENGTH)
      throw new ValidationException("Description trop longue");
    if (defi.difficulte() < MIN_DIFFICULTY || defi.difficulte() > MAX_DIFFICULTY)
      throw new ValidationException("La difficulté doit être comprise entre 1 et 5");
    validateAbandonReason(defi.motifAbandon());
    if (defi.statut() == DefiStatut.ABANDONNÉ
        && (defi.motifAbandon() == null || defi.motifAbandon().isBlank()))
      throw new ValidationException("Un motif d’abandon est obligatoire");
  }

  private void requireUserId(long userId) {
    if (userId <= 0) throw new ValidationException("Le profil est invalide");
  }

  private void validateAbandonReason(String reason) {
    if (reason != null && reason.length() > MAX_ABANDON_REASON_LENGTH)
      throw new ValidationException("Le motif d’abandon ne doit pas dépasser 500 caractères");
  }
}
