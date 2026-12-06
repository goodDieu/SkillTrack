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

  /** Message key of the error raised when a programme day is edited from the milestones. */
  public static final String PROGRAMME_MILESTONE_KEY = "validation.milestone.programme";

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
      throw new ValidationException(PROGRAMME_MILESTONE_KEY);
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
      throw new ValidationException("validation.milestone.doneDate.future");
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
    if (id <= 0) throw new ValidationException("validation.milestone.invalid");
    Jalon existing =
        dao.findMilestone(userId, id)
            .orElseThrow(() -> new ValidationException("validation.milestone.notFound"));
    if (dao.isProgrammeObjective(userId, existing.objectifId()))
      throw new ValidationException(PROGRAMME_MILESTONE_KEY);
    return existing;
  }

  private static String validMilestoneLabel(String label) {
    if (label == null || label.isBlank())
      throw new ValidationException("validation.milestone.required");
    String clean = label.trim();
    if (clean.length() > MAX_MILESTONE_LENGTH)
      throw new ValidationException("validation.milestone.max300");
    return clean;
  }

  public List<Long> findCompetenceIds(long userId, long objectifId) {
    requireUserId(userId);
    return dao.findCompetenceIds(userId, objectifId);
  }

  public void setCompetences(long userId, long objectifId, List<Long> competenceIds) {
    requireUserId(userId);
    if (competenceIds == null) throw new ValidationException("validation.skill.selection.invalid");
    if (objectifId <= 0) throw new ValidationException("validation.objective.invalid");
    for (Long competenceId : competenceIds) {
      if (competenceId == null || competenceId <= 0)
        throw new ValidationException("validation.skill.invalid");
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
    if (objectif == null) throw new ValidationException("validation.objective.required");
    requireUserId(objectif.userId());
    if (objectif.type() == null) throw new ValidationException("validation.type.required");
    if (objectif.statut() == null) throw new ValidationException("validation.status.required");
    if (objectif.dateCreation() == null)
      throw new ValidationException("validation.creationDate.required");
    if (objectif.titre() == null || objectif.titre().isBlank())
      throw new ValidationException("validation.title.required");
    if (objectif.titre().trim().length() > MAX_TITLE_LENGTH)
      throw new ValidationException("validation.title.max300");
    if (objectif.description() != null && objectif.description().length() > MAX_DESCRIPTION_LENGTH)
      throw new ValidationException("validation.description.max10000");
    if (objectif.dateDebut() == null || objectif.dateCible() == null)
      throw new ValidationException("validation.objective.dates.required");
    if (objectif.dateCible().toLocalDate().isBefore(objectif.dateDebut()))
      throw new ValidationException("validation.objective.deadline.beforeStart");
    if (objectif.priorite() < MIN_PRIORITY || objectif.priorite() > MAX_PRIORITY)
      throw new ValidationException("validation.objective.priority.range");
    if (objectif.motifAbandon() != null
        && objectif.motifAbandon().length() > MAX_ABANDON_REASON_LENGTH)
      throw new ValidationException("validation.abandonReason.max500");
    if (objectif.statut() == ObjectifStatut.ABANDONNÉ
        && (objectif.motifAbandon() == null || objectif.motifAbandon().isBlank()))
      throw new ValidationException("validation.abandonReason.required");
  }

  private void requireUserId(long userId) {
    if (userId <= 0) throw new ValidationException("validation.profile.invalid");
  }
}
