package com.skilltrack.service;

import com.skilltrack.dao.NotificationDao;
import com.skilltrack.model.Notification;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.util.ValidationException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;

public final class NotificationService {
  private static final String DEADLINE_TYPE = "ECHEANCE_OBJECTIF";
  private static final String WEEKLY_RECAP_TYPE = "RECAP_HEBDO";
  private static final DateTimeFormatter DEADLINE_DATE_FORMAT =
      DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH);
  private static final DateTimeFormatter DEADLINE_TIME_FORMAT =
      DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH);
  private final NotificationDao dao;
  private final ObjectifService objectifService;
  private final DefiService defiService;

  public NotificationService(
      NotificationDao dao, ObjectifService objectifService, DefiService defiService) {
    this.dao = dao;
    this.objectifService = objectifService;
    this.defiService = defiService;
  }

  public List<Notification> findAll(long userId) {
    requireUserId(userId);
    return dao.findAllForUser(userId);
  }

  /** Unread notifications of the profile, counted by the database. */
  public int countUnread(long userId) {
    requireUserId(userId);
    return dao.countUnread(userId);
  }

  public boolean markRead(long userId, long id) {
    requireUserId(userId);
    return dao.markRead(userId, id);
  }

  public int markAllRead(long userId) {
    requireUserId(userId);
    return dao.markAllRead(userId);
  }

  public boolean delete(long userId, long id) {
    requireUserId(userId);
    return dao.delete(userId, id);
  }

  public List<Notification> createDueObjectiveNotifications(long userId) {
    requireUserId(userId);
    List<Notification> created = new java.util.ArrayList<>();
    LocalDateTime now = LocalDateTime.now();
    LocalDate today = now.toLocalDate();
    LocalDateTime reminderWindow = now.plusDays(7);
    for (Objectif objectif : objectifService.findAll(userId)) {
      boolean active =
          objectif.statut() == ObjectifStatut.PLANIFIÉ
              || objectif.statut() == ObjectifStatut.EN_COURS;
      if (!active
          || objectif.dateCible().isAfter(reminderWindow)
          || dao.exists(userId, DEADLINE_TYPE, "OBJECTIF", objectif.id())) continue;
      LocalDate deadlineDate = objectif.dateCible().toLocalDate();
      boolean isToday = deadlineDate.isEqual(today);
      String dueDescription;
      if (objectif.dateCible().isBefore(now)) {
        dueDescription =
            isToday
                ? "était prévue aujourd’hui"
                : "était prévue le " + deadlineDate.format(DEADLINE_DATE_FORMAT);
      } else if (isToday) {
        dueDescription = "est prévue aujourd’hui";
      } else {
        dueDescription = "arrive le " + deadlineDate.format(DEADLINE_DATE_FORMAT);
      }
      String message =
          "Échéance de l’objectif « "
              + objectif.titre()
              + " » "
              + dueDescription
              + " à "
              + objectif.dateCible().format(DEADLINE_TIME_FORMAT);
      Notification notification =
          new Notification(
              0,
              userId,
              DEADLINE_TYPE,
              message,
              LocalDateTime.now(),
              false,
              "OBJECTIF",
              objectif.id(),
              "IN_APP");
      Notification persisted = dao.create(notification);
      created.add(persisted != null ? persisted : notification);
    }
    return List.copyOf(created);
  }

  public List<Notification> createWeeklyRecap(long userId) {
    requireUserId(userId);
    LocalDate weekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    long weekReference = weekStart.toEpochDay();

    LocalDateTime start = weekStart.atStartOfDay();
    LocalDateTime end = start.plusWeeks(1);
    long resolved =
        defiService.findAll(userId).stream()
            .filter(defi ->
                defi.dateResolution()
                    .filter(date -> !date.isBefore(start) && date.isBefore(end))
                    .isPresent())
            .count();
    String message =
        resolved == 0
            ? "Votre récapitulatif de la semaine : poursuivez vos apprentissages à votre rythme."
            : "Cette semaine, vous avez résolu "
                + resolved
                + (resolved == 1 ? " défi. Bravo !" : " défis. Bravo !");
    Notification recap =
        new Notification(
            0,
            userId,
            WEEKLY_RECAP_TYPE,
            message,
            LocalDateTime.now(),
            false,
            "SEMAINE",
            weekReference,
            "IN_APP");
    return dao.createWeeklyRecapIfAbsent(recap).map(List::of).orElseGet(List::of);
  }

  private void requireUserId(long userId) {
    if (userId <= 0) throw new ValidationException("validation.profile.invalid");
  }
}
