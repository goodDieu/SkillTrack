package com.skilltrack.service;

import com.skilltrack.dao.ObjectifDao;
import com.skilltrack.model.Jalon;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.util.ValidationException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ObjectifService {
  public static final int MAX_TITLE_LENGTH = 300;
  public static final int MAX_MILESTONE_LENGTH = 300;
  public static final String PROGRAMME_MILESTONE_MESSAGE =
      "Ce jalon est un jour de programme : modifiez-le depuis l’écran Programmes";
  public static final int MAX_DESCRIPTION_LENGTH = 10_000;
  public static final int MAX_ABANDON_REASON_LENGTH = 500;
  private static final int MIN_PRIORITY = 1;
  private static final int MAX_PRIORITY = 5;

  private final ObjectifDao dao;

  public ObjectifService(ObjectifDao dao) {
    this.dao = dao;
  }

  public Objectif create(Objectif objectif) {
    validate(objectif);
    return dao.create(objectif);
  }

  public List<Objectif> findAll(long userId) {
    requireUserId(userId);
    return dao.findAllForUser(userId);
  }

  public Objectif update(Objectif objectif) {
    validate(objectif);
    Objectif updated =
        new Objectif(
            objectif.id(),
            objectif.userId(),
            objectif.titre(),
            objectif.description(),
            objectif.type(),
            objectif.dateDebut(),
            objectif.dateCible(),
            objectif.statut(),
            objectif.priorite(),
            objectif.motifAbandon(),
            objectif.dateCreation(),
            LocalDateTime.now());
    return dao.update(updated);
  }

  public boolean delete(long userId, long id) {
    requireUserId(userId);
    return dao.delete(userId, id);
  }

  public List<Jalon> findMilestones(long userId, long id) {
    requireUserId(userId);
    return dao.findMilestones(userId, id);
  }

  public java.util.Map<Long, List<Jalon>> findMilestonesForUser(long userId) {
    requireUserId(userId);
    return dao.findMilestonesForUser(userId);
  }

  public Jalon addMilestone(long userId, long id, String label) {
    requireUserId(userId);
    String clean = validMilestoneLabel(label);
    if (dao.isProgrammeObjective(userId, id))
      throw new ValidationException(PROGRAMME_MILESTONE_MESSAGE);
    return dao.addMilestone(userId, id, clean);
  }

  public Jalon setMilestoneDone(long userId, long id, boolean done) {
    requireUserId(userId);
    return dao.setMilestoneDone(userId, id, done);
  }

  /**
   * Renames a milestone and, when it is done, corrects its completion date. Programme days are
   * edited from their programme so that the plan and its milestones stay identical.
   */
  public Jalon updateMilestone(long userId, long id, String label, LocalDate doneDate) {
    requireUserId(userId);
    String clean = validMilestoneLabel(label);
    Jalon existing = requireEditableMilestone(userId, id);
    if (existing.fait() && doneDate != null && doneDate.isAfter(LocalDate.now()))
      throw new ValidationException("La date de réalisation ne peut pas être dans le futur");
    return dao.updateMilestone(userId, id, clean, existing.fait() ? doneDate : null);
  }

  /**
   * Deletes a milestone; the following ones move up so that the order stays continuous and the
   * objective progress is computed on the remaining milestones.
   */
  public boolean deleteMilestone(long userId, long id) {
    requireUserId(userId);
    requireEditableMilestone(userId, id);
    return dao.deleteMilestone(userId, id);
  }

  /** True when the objective is driven by a programme and its milestones are read-only here. */
  public boolean isProgrammeObjective(long userId, long objectifId) {
    requireUserId(userId);
    return dao.isProgrammeObjective(userId, objectifId);
  }

  private Jalon requireEditableMilestone(long userId, long id) {
    if (id <= 0) throw new ValidationException("Le jalon est invalide");
    Jalon existing =
        dao.findMilestone(userId, id)
            .orElseThrow(() -> new ValidationException("Ce jalon n’existe plus"));
    if (dao.isProgrammeObjective(userId, existing.objectifId()))
      throw new ValidationException(PROGRAMME_MILESTONE_MESSAGE);
    return existing;
  }

  private static String validMilestoneLabel(String label) {
    if (label == null || label.isBlank()) throw new ValidationException("Le jalon est obligatoire");
    String clean = label.trim();
    if (clean.length() > MAX_MILESTONE_LENGTH)
      throw new ValidationException("Le jalon ne doit pas dépasser 300 caractères");
    return clean;
  }

  public List<Long> findCompetenceIds(long userId, long objectifId) {
    requireUserId(userId);
    return dao.findCompetenceIds(userId, objectifId);
  }

  public void setCompetences(long userId, long objectifId, List<Long> competenceIds) {
    requireUserId(userId);
    if (competenceIds == null)
      throw new ValidationException("La sélection de compétences est invalide");
    if (objectifId <= 0) throw new ValidationException("L’objectif est invalide");
    for (Long competenceId : competenceIds) {
      if (competenceId == null || competenceId <= 0)
        throw new ValidationException("Une compétence sélectionnée est invalide");
    }
    dao.replaceCompetences(userId, objectifId, competenceIds);
  }

  public double progress(long userId, long id) {
    List<Jalon> milestones = findMilestones(userId, id);
    return ProgressionCalculator.milestoneProgress(milestones);
  }

  public double progress(Objectif objectif) {
    if (objectif.statut() == ObjectifStatut.ATTEINT) return 100;
    return progress(objectif.userId(), objectif.id());
  }

  private void validate(Objectif objectif) {
    if (objectif == null) throw new ValidationException("L’objectif est obligatoire");
    requireUserId(objectif.userId());
    if (objectif.type() == null) throw new ValidationException("Le type est obligatoire");
    if (objectif.statut() == null) throw new ValidationException("Le statut est obligatoire");
    if (objectif.dateCreation() == null)
      throw new ValidationException("La date de création est obligatoire");
    if (objectif.titre() == null || objectif.titre().isBlank())
      throw new ValidationException("Le titre est obligatoire");
    if (objectif.titre().trim().length() > MAX_TITLE_LENGTH)
      throw new ValidationException("Le titre ne doit pas dépasser 300 caractères");
    if (objectif.description() != null && objectif.description().length() > MAX_DESCRIPTION_LENGTH)
      throw new ValidationException("La description ne doit pas dépasser 10 000 caractères");
    if (objectif.dateDebut() == null || objectif.dateCible() == null)
      throw new ValidationException("Les dates de début et d’échéance sont obligatoires");
    if (objectif.dateCible().toLocalDate().isBefore(objectif.dateDebut()))
      throw new ValidationException("L’échéance ne peut pas précéder la date de début");
    if (objectif.priorite() < MIN_PRIORITY || objectif.priorite() > MAX_PRIORITY)
      throw new ValidationException("La priorité doit être comprise entre 1 et 5");
    if (objectif.motifAbandon() != null
        && objectif.motifAbandon().length() > MAX_ABANDON_REASON_LENGTH)
      throw new ValidationException("Le motif d’abandon ne doit pas dépasser 500 caractères");
    if (objectif.statut() == ObjectifStatut.ABANDONNÉ
        && (objectif.motifAbandon() == null || objectif.motifAbandon().isBlank()))
      throw new ValidationException("Un motif d’abandon est obligatoire");
  }

  private void requireUserId(long userId) {
    if (userId <= 0) throw new ValidationException("Le profil est invalide");
  }
}
