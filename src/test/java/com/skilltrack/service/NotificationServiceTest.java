package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.skilltrack.dao.NotificationDao;
import com.skilltrack.model.Notification;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.model.ObjectifType;
import com.skilltrack.util.ValidationException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class NotificationServiceTest {
  @Test
  void createsOneInAppReminderForAnUpcomingActiveObjectiveAndReturnsPersistedId() {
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
    when(notificationDao.wasEmitted(9, "ECHEANCE_OBJECTIF", "OBJECTIF", 4)).thenReturn(false);
    when(notificationDao.createOnce(any()))
        .thenAnswer(invocation -> {
          Notification input = invocation.getArgument(0);
          return Optional.of(
              new Notification(
                  42L,
                  input.userId(),
                  input.type(),
                  input.message(),
                  input.dateCreation(),
                  input.lu(),
                  input.refType(),
                  input.refId(),
                  input.canal()));
        });
    NotificationService service =
        new NotificationService(notificationDao, objectifService, mock(DefiService.class));

    var created = service.createDueObjectiveNotifications(9);

    assertThat(created).hasSize(1);
    assertThat(created.getFirst().id()).isEqualTo(42L);
    assertThat(created.getFirst().message())
        .contains("Préparer mon portfolio")
        .contains("18:30")
        .doesNotContain("  ");
    verify(notificationDao)
        .createOnce(
            argThat(notification ->
                notification.userId() == 9
                    && notification.refId() == 4L
                    && "IN_APP".equals(notification.canal())
                    && !notification.lu()));
    verify(notificationDao).wasEmitted(9, "ECHEANCE_OBJECTIF", "OBJECTIF", 4);
  }

  @Test
  void formatsSameDayOverdueReminderWithoutMissingDate() {
    NotificationDao notificationDao = mock(NotificationDao.class);
    ObjectifService objectifService = mock(ObjectifService.class);
    LocalDateTime now = LocalDateTime.now();
    LocalDateTime earlierToday =
        now.toLocalDate().atStartOfDay().isBefore(now) ? now.minusMinutes(1) : now;
    if (!earlierToday.isBefore(now)) return;
    Objectif objective =
        new Objectif(
            7,
            9,
            "Livrer sprint",
            "",
            ObjectifType.COURT_TERME,
            now.toLocalDate().minusDays(1),
            earlierToday,
            ObjectifStatut.EN_COURS,
            3,
            null,
            now.minusDays(1),
            now.minusDays(1));
    when(objectifService.findAll(9)).thenReturn(List.of(objective));
    when(notificationDao.wasEmitted(9, "ECHEANCE_OBJECTIF", "OBJECTIF", 7)).thenReturn(false);
    when(notificationDao.createOnce(any()))
        .thenAnswer(invocation -> Optional.of(invocation.getArgument(0)));

    var created =
        new NotificationService(notificationDao, objectifService, mock(DefiService.class))
            .createDueObjectiveNotifications(9);

    assertThat(created).hasSize(1);
    assertThat(created.getFirst().message())
        .contains("était prévue aujourd’hui à ")
        .doesNotContain("  ");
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
    when(notificationDao.wasEmitted(9, "ECHEANCE_OBJECTIF", "OBJECTIF", 4)).thenReturn(true);

    new NotificationService(notificationDao, objectifService, mock(DefiService.class))
        .createDueObjectiveNotifications(9);

    verify(notificationDao, never()).createOnce(any());
  }

  @Test
  void createsOneWeeklyRecapAndUsesWeekAsTheIdempotencyKey() {
    NotificationDao notificationDao = mock(NotificationDao.class);
    DefiService defiService = mock(DefiService.class);
    when(defiService.findAll(9)).thenReturn(List.of());
    when(notificationDao.createWeeklyRecapIfAbsent(any()))
        .thenAnswer(invocation -> Optional.of(invocation.getArgument(0)));

    var created =
        new NotificationService(notificationDao, mock(ObjectifService.class), defiService)
            .createWeeklyRecap(9);

    assertThat(created).hasSize(1);
    assertThat(created.getFirst().type()).isEqualTo("RECAP_HEBDO");
    verify(notificationDao)
        .createWeeklyRecapIfAbsent(argThat(notification -> notification.userId() == 9));
  }

  @Test
  void rejectsInvalidUserId() {
    NotificationService service =
        new NotificationService(
            mock(NotificationDao.class), mock(ObjectifService.class), mock(DefiService.class));

    assertThatThrownBy(() -> service.findAll(0)).isInstanceOf(ValidationException.class);
    assertThatThrownBy(() -> service.createWeeklyRecap(-1)).isInstanceOf(ValidationException.class);
  }

  @Test
  void countsUnreadThroughTheDaoForTheGivenProfile() {
    NotificationDao notificationDao = mock(NotificationDao.class);
    when(notificationDao.countUnread(9)).thenReturn(3);
    NotificationService service =
        new NotificationService(
            notificationDao, mock(ObjectifService.class), mock(DefiService.class));

    assertThat(service.countUnread(9)).isEqualTo(3);
    verify(notificationDao).countUnread(9);
    assertThatThrownBy(() -> service.countUnread(0)).isInstanceOf(ValidationException.class);
    verifyNoMoreInteractions(notificationDao);
  }
}
