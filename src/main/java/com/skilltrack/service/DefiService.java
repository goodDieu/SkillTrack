package com.skilltrack.service;

import com.skilltrack.dao.DefiDao;
import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import com.skilltrack.util.ValidationException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Business rules for learning challenges, including Kanban transitions and Top-3 Focus cap. */
public final class DefiService {
  public static final int MAX_TITLE_LENGTH = 300;
  public static final int MAX_DESCRIPTION_LENGTH = 10_000;
  public static final int MAX_ABANDON_REASON_LENGTH = 500;
  public static final int MAX_FOCUS_COUNT = 3;
  private static final int MIN_DIFFICULTY = 1;
  private static final int MAX_DIFFICULTY = 5;
  private final DefiDao dao;

  public DefiService(DefiDao dao) {
    this.dao = dao;
  }

  public Defi create(Defi defi) {
    validate(defi);
    if (defi.statut() == DefiStatut.RÉSOLU)
      throw new ValidationException("Une résolution exige au moins une démarche réussie");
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

  public Set<Long> findFocusedIds(long userId) {
    requireUserId(userId);
    return dao.findFocusedIds(userId);
  }

  public void setFocus(long userId, long id, boolean focused) {
    requireUserId(userId);
    Defi defi =
        dao.findById(userId, id).orElseThrow(() -> new ValidationException("Défi introuvable"));
    if (focused) {
      if (defi.statut() != DefiStatut.OUVERT && defi.statut() != DefiStatut.EN_COURS) {
        throw new ValidationException(
            "Seuls les défis actifs (Pas encore ou En cours) peuvent être épinglés en Focus");
      }
      Set<Long> currentFocus = dao.findFocusedIds(userId);
      if (!currentFocus.contains(id) && dao.countActiveFocused(userId) >= MAX_FOCUS_COUNT) {
        throw new ValidationException(
            "Maximum 3 tâches en Focus simultanément. Retirez une étoile avant d’en ajouter une autre.");
      }
    }
    dao.setFocused(userId, id, focused);
  }

  public Defi moveToStatus(long userId, long id, DefiStatut targetStatus) {
    requireUserId(userId);
    if (targetStatus == null) throw new ValidationException("Le statut est obligatoire");
    if (targetStatus == DefiStatut.ABANDONNÉ) {
      throw new ValidationException("Un motif d’abandon est obligatoire");
    }
    if (targetStatus == DefiStatut.RÉSOLU) {
      return resolve(userId, id);
    }
    Defi defi =
        dao.findById(userId, id).orElseThrow(() -> new ValidationException("Défi introuvable"));
    if (defi.statut() == targetStatus) return defi;
    LocalDateTime now = LocalDateTime.now();
    return dao.update(
        new Defi(
            defi.id(),
            defi.userId(),
            defi.objectifId(),
            defi.titre(),
            defi.description(),
            defi.categorie(),
            null,
            targetStatus,
            defi.difficulte(),
            defi.dateCreation(),
            Optional.empty(),
            now));
  }

  public Defi resolve(long userId, long id) {
    requireUserId(userId);
    Defi defi =
        dao.findById(userId, id).orElseThrow(() -> new ValidationException("Défi introuvable"));
    if (!dao.hasSuccessfulDemarche(userId, id))
      throw new ValidationException("Une résolution exige au moins une démarche réussie");
    LocalDateTime now = LocalDateTime.now();
    Defi resolved =
        dao.update(
            new Defi(
                defi.id(),
                defi.userId(),
                defi.objectifId(),
                defi.titre(),
                defi.description(),
                defi.categorie(),
                null,
                DefiStatut.RÉSOLU,
                defi.difficulte(),
                defi.dateCreation(),
                Optional.of(now),
                now));
    dao.setFocused(userId, id, false);
    return resolved;
  }

  public Defi abandon(long userId, long id, String motif) {
    requireUserId(userId);
    if (motif == null || motif.isBlank())
      throw new ValidationException("Un motif d'abandon est obligatoire");
    validateAbandonReason(motif.trim());
    Defi defi =
        dao.findById(userId, id).orElseThrow(() -> new ValidationException("Défi introuvable"));
    Defi abandoned =
        dao.update(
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
                Optional.empty(),
                LocalDateTime.now()));
    dao.setFocused(userId, id, false);
    return abandoned;
  }

  public Defi update(Defi defi) {
    validate(defi);
    if (defi.statut() == DefiStatut.RÉSOLU && !dao.hasSuccessfulDemarche(defi.userId(), defi.id()))
      throw new ValidationException("Une résolution exige au moins une démarche réussie");
    Defi updated = dao.update(defi);
    if (defi.statut() == DefiStatut.RÉSOLU || defi.statut() == DefiStatut.ABANDONNÉ) {
      dao.setFocused(defi.userId(), defi.id(), false);
    }
    return updated;
  }

  public boolean delete(long userId, long id) {
    requireUserId(userId);
    return dao.delete(userId, id);
  }

  private void validate(Defi defi) {
    if (defi == null) throw new ValidationException("Le défi est obligatoire");
    requireUserId(defi.userId());
    if (defi.statut() == null) throw new ValidationException("Le statut est obligatoire");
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
