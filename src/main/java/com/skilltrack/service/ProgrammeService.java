package com.skilltrack.service;

import com.skilltrack.dao.ProgrammeDao;
import com.skilltrack.model.Jalon;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.model.ObjectifType;
import com.skilltrack.model.Programme;
import com.skilltrack.model.ProgrammeSession;
import com.skilltrack.model.ProgrammeType;
import com.skilltrack.util.ValidationException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Guided programmes. Each programme is an objective whose daily milestones carry the "day done"
 * state, so dashboards and the weekly journal reflect it without a parallel progress system.
 */
public final class ProgrammeService {
  /** Streak tolerance: one missed day is bridged, two in a row break it. */
  public static final int STREAK_GRACE_DAYS = 1;

  public static final int MAX_NOTE_LENGTH = 500;
  public static final int MAX_SESSION_MINUTES = 1440;
  public static final String CUSTOM_PLAN_ID = "custom-program";

  /** Read-only snapshot of a programme for display. */
  public record Overview(
      Programme programme,
      int totalDays,
      Set<Integer> doneDays,
      int currentDay,
      String currentReading,
      int daysBehind,
      int streak,
      int longestStreak,
      int totalMinutes,
      boolean complete,
      List<String> dailyPlan) {}

  private final ProgrammeDao dao;
  private final ObjectifService objectifService;

  public ProgrammeService(ProgrammeDao dao, ObjectifService objectifService) {
    this.dao = Objects.requireNonNull(dao);
    this.objectifService = Objects.requireNonNull(objectifService);
  }

  /** Creates the programme, its objective and one milestone per day, atomically. */
  public Programme start(
      long userId, ProgrammeType type, String packId, String title, LocalDate today) {
    requireUserId(userId);
    if (type != ProgrammeType.LECTURE)
      throw new ValidationException("Ce type de programme n'est pas encore disponible");
    if (title == null || title.isBlank()) throw new ValidationException("Le titre est obligatoire");
    if (title.trim().length() > ObjectifService.MAX_TITLE_LENGTH)
      throw new ValidationException("Le titre est trop long");
    ReadingPlan plan;
    try {
      plan = ReadingPlan.load(packId);
    } catch (IllegalArgumentException exception) {
      throw new ValidationException("Modèle de programme inconnu");
    }
    List<String> labels = new ArrayList<>();
    for (int day = 1; day <= plan.durationDays(); day++) {
      labels.add("Jour " + day + " : " + plan.readingForDay(day));
    }
    String description =
        "Programme de lecture sur "
            + plan.durationDays()
            + " jours (suivi uniquement, aucun texte intégré).";
    return create(userId, type, plan.id(), title, plan.durationDays(), today, labels, description);
  }

  /** Creates a user-defined programme with one custom milestone for each planned day. */
  public Programme startCustom(
      long userId, String title, int durationDays, List<String> dailyPlan, LocalDate today) {
    requireUserId(userId);
    validateTitle(title);
    if (durationDays < 1 || durationDays > 366)
      throw new ValidationException("La durée doit être comprise entre 1 et 366 jours");
    if (today == null) throw new ValidationException("La date de début est obligatoire");
    List<String> labels = dailyLabels(durationDays, dailyPlan);
    return create(
        userId, ProgrammeType.LECTURE, CUSTOM_PLAN_ID, title, durationDays, today, labels, null);
  }

  public List<Programme> findAll(long userId) {
    requireUserId(userId);
    return dao.findAllForUser(userId);
  }

  /** Updates a programme while retaining progress for days that remain in the edited plan. */
  public Programme updateCustom(
      long userId, long programmeId, String title, int durationDays, List<String> dailyPlan) {
    Programme existing = require(userId, programmeId);
    validateTitle(title);
    if (durationDays < 1 || durationDays > 366)
      throw new ValidationException("La durée doit être comprise entre 1 et 366 jours");
    List<String> labels = dailyLabels(durationDays, dailyPlan);
    Objectif objective =
        objectifService.findAll(userId).stream()
            .filter(value -> value.id() == existing.objectifId())
            .findFirst()
            .orElseThrow(() -> new ValidationException("Objectif du programme introuvable"));
    List<Jalon> milestones = objectifService.findMilestones(userId, existing.objectifId());
    boolean complete =
        durationDays <= milestones.size()
            && milestones.stream()
                .filter(milestone -> milestone.ordre() <= durationDays)
                .allMatch(Jalon::fait);
    ObjectifStatut status =
        objective.statut() == ObjectifStatut.ABANDONNÉ
            ? ObjectifStatut.ABANDONNÉ
            : complete ? ObjectifStatut.ATTEINT : ObjectifStatut.EN_COURS;
    LocalDateTime now = LocalDateTime.now();
    Objectif updatedObjective =
        new Objectif(
            objective.id(),
            objective.userId(),
            title.trim(),
            objective.description(),
            objective.type(),
            existing.dateDebut(),
            existing.dateDebut().plusDays(durationDays - 1L).atTime(23, 59),
            status,
            objective.priorite(),
            objective.motifAbandon(),
            objective.dateCreation(),
            now);
    Programme updated =
        new Programme(
            existing.id(),
            existing.userId(),
            existing.objectifId(),
            existing.type(),
            CUSTOM_PLAN_ID,
            existing.dateDebut(),
            durationDays,
            now);
    return dao.update(updated, updatedObjective, labels);
  }

  private static List<String> dailyLabels(int durationDays, List<String> dailyPlan) {
    if (dailyPlan == null || dailyPlan.size() != durationDays)
      throw new ValidationException("Il faut définir une étape pour chaque jour du programme");
    List<String> labels = new ArrayList<>(durationDays);
    for (int day = 1; day <= durationDays; day++) {
      String step = dailyPlan.get(day - 1);
      if (step == null || step.isBlank())
        throw new ValidationException("Chaque jour doit avoir une étape définie");
      String cleanStep = step.trim();
      if (cleanStep.length() > 289)
        throw new ValidationException("Une étape ne doit pas dépasser 289 caractères");
      labels.add("Jour " + day + " : " + cleanStep);
    }
    return List.copyOf(labels);
  }

  public Overview overview(long userId, long programmeId, LocalDate today) {
    Programme programme = require(userId, programmeId);
    List<Jalon> milestones = objectifService.findMilestones(userId, programme.objectifId());
    List<ProgrammeSession> sessions = dao.findSessions(userId, programmeId);
    boolean custom = CUSTOM_PLAN_ID.equals(programme.packId());
    ReadingPlan plan = custom ? null : ReadingPlan.load(programme.packId());
    List<String> dailyPlan =
        custom
            ? milestones.stream().map(milestone -> stripDayPrefix(milestone.libelle())).toList()
            : java.util.stream.IntStream.rangeClosed(1, programme.dureeJours())
                .mapToObj(plan::readingForDay)
                .toList();

    Set<Integer> done = new HashSet<>();
    Set<LocalDate> active = new HashSet<>();
    for (Jalon milestone : milestones) {
      if (milestone.fait()) {
        done.add(milestone.ordre());
        milestone.dateFait().ifPresent(active::add);
      }
    }
    int minutes = 0;
    for (ProgrammeSession session : sessions) {
      minutes += session.minutes();
      active.add(session.date());
    }
    int current = currentDay(programme.dureeJours(), done);
    int daysBehind =
        custom
            ? daysBehind(programme, current, today, done)
            : plan.daysBehind(programme.dateDebut(), today, done);
    return new Overview(
        programme,
        programme.dureeJours(),
        Set.copyOf(done),
        current,
        dailyPlan.get(current - 1),
        daysBehind,
        StreakCalculator.currentStreak(active, today, STREAK_GRACE_DAYS),
        StreakCalculator.longestStreak(active),
        minutes,
        done.size() == programme.dureeJours(),
        dailyPlan);
  }

  private Programme create(
      long userId,
      ProgrammeType type,
      String packId,
      String title,
      int durationDays,
      LocalDate today,
      List<String> labels,
      String description) {
    LocalDateTime now = LocalDateTime.now();
    Objectif objectif =
        new Objectif(
            0,
            userId,
            title.trim(),
            description,
            ObjectifType.COURT_TERME,
            today,
            today.plusDays(durationDays - 1L).atTime(23, 59),
            ObjectifStatut.EN_COURS,
            3,
            null,
            now,
            now);
    Programme programme = new Programme(0, userId, 0, type, packId, today, durationDays, now);
    return dao.create(programme, objectif, labels);
  }

  private static void validateTitle(String title) {
    if (title == null || title.isBlank()) throw new ValidationException("Le titre est obligatoire");
    if (title.trim().length() > ObjectifService.MAX_TITLE_LENGTH)
      throw new ValidationException("Le titre est trop long");
  }

  private static int currentDay(int totalDays, Set<Integer> doneDays) {
    for (int day = 1; day <= totalDays; day++) {
      if (!doneDays.contains(day)) return day;
    }
    return totalDays;
  }

  private static int daysBehind(
      Programme programme, int currentDay, LocalDate today, Set<Integer> doneDays) {
    if (doneDays.size() == programme.dureeJours()) return 0;
    int expected =
        Math.min(
            programme.dureeJours(),
            Math.max(
                1,
                (int) java.time.temporal.ChronoUnit.DAYS.between(programme.dateDebut(), today)
                    + 1));
    return Math.max(0, expected - currentDay);
  }

  private static String stripDayPrefix(String label) {
    int separator = label.indexOf(" : ");
    return separator < 0 ? label : label.substring(separator + 3);
  }

  /** Marks a programme day (1-based) done or not done and keeps the objective status in sync. */
  public void setDayDone(long userId, long programmeId, int day, boolean done) {
    Programme programme = require(userId, programmeId);
    if (day < 1 || day > programme.dureeJours())
      throw new ValidationException("Jour hors du programme");
    List<Jalon> milestones = objectifService.findMilestones(userId, programme.objectifId());
    Jalon target =
        milestones.stream()
            .filter(m -> m.ordre() == day)
            .findFirst()
            .orElseThrow(() -> new ValidationException("Jour introuvable"));
    if (target.fait() != done) objectifService.setMilestoneDone(userId, target.id(), done);

    boolean allDone =
        objectifService.findMilestones(userId, programme.objectifId()).stream()
            .allMatch(Jalon::fait);
    objectifService.findAll(userId).stream()
        .filter(o -> o.id() == programme.objectifId())
        .findFirst()
        .ifPresent(objectif -> {
          ObjectifStatut wanted = allDone ? ObjectifStatut.ATTEINT : ObjectifStatut.EN_COURS;
          if (objectif.statut() != wanted && objectif.statut() != ObjectifStatut.ABANDONNÉ) {
            objectifService.update(
                new Objectif(
                    objectif.id(),
                    objectif.userId(),
                    objectif.titre(),
                    objectif.description(),
                    objectif.type(),
                    objectif.dateDebut(),
                    objectif.dateCible(),
                    wanted,
                    objectif.priorite(),
                    objectif.motifAbandon(),
                    objectif.dateCreation(),
                    objectif.dateMaj()));
          }
        });
  }

  /** Adds reading time to the accumulated total of a programme day. */
  public ProgrammeSession recordSession(
      long userId, long programmeId, int day, int minutes, String note, LocalDate today) {
    Programme programme = require(userId, programmeId);
    if (day < 1 || day > programme.dureeJours())
      throw new ValidationException("Jour hors du programme");
    if (minutes < 1 || minutes > MAX_SESSION_MINUTES)
      throw new ValidationException("La durée doit être comprise entre 1 et 1440 minutes");
    String cleanNote = note == null ? null : note.trim();
    if (cleanNote != null && cleanNote.length() > MAX_NOTE_LENGTH)
      throw new ValidationException("La note ne doit pas dépasser 500 caractères");
    return dao.addSession(
        userId, programmeId, new ProgrammeSession(0, programmeId, day, today, minutes, cleanNote));
  }

  public boolean delete(long userId, long programmeId) {
    requireUserId(userId);
    return dao.delete(userId, programmeId);
  }

  private Programme require(long userId, long programmeId) {
    requireUserId(userId);
    return dao.find(userId, programmeId)
        .orElseThrow(() -> new ValidationException("Programme introuvable"));
  }

  private static void requireUserId(long userId) {
    if (userId <= 0) throw new ValidationException("Profil utilisateur invalide");
  }
}
