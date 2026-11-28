package com.skilltrack.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.model.Notification;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class NotificationDaoJdbcTest {
  @Test
  void storesAndUpdatesInboxNotificationsForTheOwningUser() throws Exception {
    try (Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        Statement statement = connection.createStatement()) {
      statement.execute(
          "CREATE TABLE notification (id INTEGER PRIMARY KEY, user_id INTEGER NOT NULL, type TEXT NOT NULL, "
              + "message TEXT NOT NULL, date_creation TEXT NOT NULL, lu INTEGER NOT NULL DEFAULT 0, "
              + "ref_type TEXT, ref_id INTEGER, canal TEXT NOT NULL)");
      statement.execute(
          "CREATE UNIQUE INDEX idx_notification_weekly_recap "
              + "ON notification(user_id,ref_id) "
              + "WHERE type='RECAP_HEBDO' AND ref_type='SEMAINE'");
      connection.setAutoCommit(false);
      NotificationDaoJdbc dao = new NotificationDaoJdbc(connection);
      Notification created =
          dao.create(
              new Notification(
                  0,
                  12,
                  "ECHEANCE_OBJECTIF",
                  "Échéance proche",
                  LocalDateTime.now(),
                  false,
                  "OBJECTIF",
                  6L,
                  "IN_APP"));

      assertThat(dao.exists(12, "ECHEANCE_OBJECTIF", "OBJECTIF", 6)).isTrue();
      assertThat(dao.findAllForUser(12))
          .singleElement()
          .satisfies(
              notification -> assertThat(notification.message()).isEqualTo("Échéance proche"));
      assertThat(dao.markRead(12, created.id())).isTrue();
      assertThat(dao.markAllRead(12)).isZero();
      assertThat(dao.delete(12, created.id())).isTrue();
      assertThat(dao.findAllForUser(12)).isEmpty();
    }
  }

  @Test
  void weeklyRecapCreationIsIdempotentAtTheDatabaseBoundary() throws Exception {
    try (Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        Statement statement = connection.createStatement()) {
      statement.execute(
          "CREATE TABLE notification (id INTEGER PRIMARY KEY, user_id INTEGER NOT NULL, type TEXT NOT NULL, "
              + "message TEXT NOT NULL, date_creation TEXT NOT NULL, lu INTEGER NOT NULL DEFAULT 0, "
              + "ref_type TEXT, ref_id INTEGER, canal TEXT NOT NULL)");
      statement.execute(
          "CREATE UNIQUE INDEX idx_notification_weekly_recap "
              + "ON notification(user_id,ref_id) "
              + "WHERE type='RECAP_HEBDO' AND ref_type='SEMAINE'");
      connection.setAutoCommit(false);
      NotificationDaoJdbc dao = new NotificationDaoJdbc(connection);
      Notification recap =
          new Notification(
              0,
              12,
              "RECAP_HEBDO",
              "Récapitulatif",
              LocalDateTime.now(),
              false,
              "SEMAINE",
              20_000L,
              "IN_APP");

      assertThat(dao.createWeeklyRecapIfAbsent(recap)).isPresent();
      assertThat(dao.createWeeklyRecapIfAbsent(recap)).isEmpty();
      assertThat(dao.findAllForUser(12)).hasSize(1);
    }
  }
}
