package com.skilltrack.service;

import com.skilltrack.dao.NotificationDao;
import com.skilltrack.model.Notification;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.util.ValidationException;
import java.time.Clock;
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
  private final Clock clock;

  public NotificationService(
      NotificationDao dao, ObjectifService objectifService, DefiService defiService) {
    this(dao, objectifService, defiService, Clock.systemDefaultZone());
  }

  /**
   * @param clock source of the current time, injectable for tests
   */
  public NotificationService(
      NotificationDao dao, ObjectifService objectifService, DefiService defiService, Clock clock) {
    this.dao = dao;
    this.objectifService = objectifService;
    this.defiService = defiService;
    this.clock = java.util.Objects.requireNonNull(clock);
  }

  /**
   * Creates the notifications that are due for the profile: deadline reminders, then the weekly
   * recap. Each one is created once (see {@link NotificationDao#createOnce}); only the newly
   * created ones are returned, so that the caller sends each of them once on the external channels.
   */
  public List<Notification> createDueNotifications(long userId) {
    List<Notification> created = new java.util.ArrayList<>(createDueObjectiveNotifications(userId));
    created.addAll(createWeeklyRecap(userId));
    return List.copyOf(created);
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
    LocalDateTime now = LocalDateTime.now(clock);
    LocalDate today = now.toLocalDate();
    LocalDateTime reminderWindow = now.plusDays(7);
    for (Objectif objectif : objectifService.findAll(userId)) {
      boolean active =
          objectif.statut() == ObjectifStatut.PLANIFIÉ
              || objectif.statut() == ObjectifStatut.EN_COURS;
      if (!active
          || objectif.dateCible().isAfter(reminderWindow)
          || dao.wasEmitted(userId, DEADLINE_TYPE, "OBJECTIF", objectif.id())) continue;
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
              0, userId, DEADLINE_TYPE, message, now, false, "OBJECTIF", objectif.id(), "IN_APP");
      dao.createOnce(notification).ifPresent(created::add);
    }
    return List.copyOf(created);
  }

  public List<Notification> createWeeklyRecap(long userId) {
    requireUserId(userId);
    LocalDate weekStart =
        LocalDate.now(clock).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    long weekReference = weekStart.toEpochDay();
    if (dao.wasEmitted(userId, WEEKLY_RECAP_TYPE, "SEMAINE", weekReference)) return List.of();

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
            LocalDateTime.now(clock),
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
