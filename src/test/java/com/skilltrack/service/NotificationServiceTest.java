package com.skilltrack.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.skilltrack.dao.NotificationDao;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.model.ObjectifType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class NotificationServiceTest {
  @Test
  void createsOneInAppReminderForAnUpcomingActiveObjective() {
    NotificationDao notificationDao = mock(NotificationDao.class);
    ObjectifService objectifService = mock(ObjectifService.class);
    LocalDate today = LocalDate.now();
    Objectif objective =
        new Objectif(
            4,
            9,
            "Préparer mon portfolio",
            "",
            ObjectifType.COURT_TERME,
            today.minusDays(2),
            today.plusDays(2).atTime(18, 30),
            ObjectifStatut.EN_COURS,
            3,
            null,
            LocalDateTime.now(),
            LocalDateTime.now());
    when(objectifService.findAll(9)).thenReturn(List.of(objective));
    when(notificationDao.exists(9, "ECHEANCE_OBJECTIF", "OBJECTIF", 4)).thenReturn(false);
    NotificationService service =
        new NotificationService(notificationDao, objectifService, mock(DefiService.class));

    var created = service.createDueObjectiveNotifications(9);

    org.assertj.core.api.Assertions.assertThat(created).hasSize(1);
    org.assertj.core.api.Assertions.assertThat(created.get(0).message())
        .contains("Préparer mon portfolio")
        .contains("18:30");
    verify(notificationDao)
        .create(
            argThat(notification ->
                notification.userId() == 9
                    && notification.refId() == 4L
                    && "IN_APP".equals(notification.canal())
                    && !notification.lu()));
    verify(notificationDao).exists(9, "ECHEANCE_OBJECTIF", "OBJECTIF", 4);
  }

  @Test
  void skipsAlreadyNotifiedObjectives() {
    NotificationDao notificationDao = mock(NotificationDao.class);
    ObjectifService objectifService = mock(ObjectifService.class);
    LocalDate today = LocalDate.now();
    Objectif objective =
        new Objectif(
            4,
            9,
            "Préparer mon portfolio",
            "",
            ObjectifType.COURT_TERME,
            today.minusDays(2),
            today.plusDays(2).atTime(18, 30),
            ObjectifStatut.EN_COURS,
            3,
            null,
            LocalDateTime.now(),
            LocalDateTime.now());
    when(objectifService.findAll(9)).thenReturn(List.of(objective));
    when(notificationDao.exists(9, "ECHEANCE_OBJECTIF", "OBJECTIF", 4)).thenReturn(true);

    new NotificationService(notificationDao, objectifService, mock(DefiService.class))
        .createDueObjectiveNotifications(9);

    verify(notificationDao, never()).create(any());
  }

  @Test
  void createsOneWeeklyRecapAndUsesWeekAsTheIdempotencyKey() {
    NotificationDao notificationDao = mock(NotificationDao.class);
    DefiService defiService = mock(DefiService.class);
    when(notificationDao.exists(
            9,
            "RECAP_HEBDO",
            "SEMAINE",
            LocalDate.now()
                .with(
                    java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
                .toEpochDay()))
        .thenReturn(false);
    when(defiService.findAll(9)).thenReturn(List.of());
    when(notificationDao.createWeeklyRecapIfAbsent(any()))
        .thenAnswer(invocation -> java.util.Optional.of(invocation.getArgument(0)));

    var created =
        new NotificationService(notificationDao, mock(ObjectifService.class), defiService)
            .createWeeklyRecap(9);

    org.assertj.core.api.Assertions.assertThat(created).hasSize(1);
    org.assertj.core.api.Assertions.assertThat(created.getFirst().type()).isEqualTo("RECAP_HEBDO");
    verify(notificationDao)
        .createWeeklyRecapIfAbsent(argThat(notification -> notification.userId() == 9));
  }
}
