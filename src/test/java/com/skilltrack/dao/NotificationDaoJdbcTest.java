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
      createEmissionRegister(statement);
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
      createEmissionRegister(statement);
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

  @Test
  void countsUnreadNotificationsOfTheActiveProfileOnly() throws Exception {
    try (Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        Statement statement = connection.createStatement()) {
      statement.execute(
          "CREATE TABLE notification (id INTEGER PRIMARY KEY, user_id INTEGER NOT NULL, type TEXT NOT NULL, "
              + "message TEXT NOT NULL, date_creation TEXT NOT NULL, lu INTEGER NOT NULL DEFAULT 0, "
              + "ref_type TEXT, ref_id INTEGER, canal TEXT NOT NULL)");
      connection.setAutoCommit(false);
      NotificationDaoJdbc dao = new NotificationDaoJdbc(connection);
      Notification first = dao.create(notification(12, false));
      dao.create(notification(12, false));
      dao.create(notification(12, true));
      dao.create(notification(30, false));

      assertThat(dao.countUnread(12)).isEqualTo(2);
      assertThat(dao.countUnread(30)).isEqualTo(1);
      assertThat(dao.countUnread(99)).isZero();

      assertThat(dao.markRead(12, first.id())).isTrue();
      assertThat(dao.countUnread(12)).isEqualTo(1);
      // Another profile cannot mark or delete these notifications.
      assertThat(dao.markRead(30, first.id())).isFalse();

      assertThat(dao.markAllRead(12)).isEqualTo(1);
      assertThat(dao.countUnread(12)).isZero();
      assertThat(dao.countUnread(30)).isEqualTo(1);

      Notification extra = dao.create(notification(12, false));
      assertThat(dao.countUnread(12)).isEqualTo(1);
      assertThat(dao.delete(12, extra.id())).isTrue();
      assertThat(dao.countUnread(12)).isZero();
    }
  }

  @Test
  void generatedNotificationIsCreatedOnceEvenAfterBeingDeleted() throws Exception {
    try (Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        Statement statement = connection.createStatement()) {
      statement.execute(
          "CREATE TABLE notification (id INTEGER PRIMARY KEY, user_id INTEGER NOT NULL, type TEXT NOT NULL, "
              + "message TEXT NOT NULL, date_creation TEXT NOT NULL, lu INTEGER NOT NULL DEFAULT 0, "
              + "ref_type TEXT, ref_id INTEGER, canal TEXT NOT NULL)");
      createEmissionRegister(statement);
      connection.setAutoCommit(false);
      NotificationDaoJdbc dao = new NotificationDaoJdbc(connection);
      Notification reminder =
          new Notification(
              0,
              12,
              "ECHEANCE_OBJECTIF",
              "Échéance proche",
              LocalDateTime.now(),
              false,
              "OBJECTIF",
              6L,
              "IN_APP");

      assertThat(dao.wasEmitted(12, "ECHEANCE_OBJECTIF", "OBJECTIF", 6)).isFalse();
      Notification created = dao.createOnce(reminder).orElseThrow();
      assertThat(dao.wasEmitted(12, "ECHEANCE_OBJECTIF", "OBJECTIF", 6)).isTrue();
      assertThat(dao.createOnce(reminder)).isEmpty();
      assertThat(dao.findAllForUser(12)).hasSize(1);

      // Deleted by the user: the reminder does not come back.
      assertThat(dao.delete(12, created.id())).isTrue();
      assertThat(dao.createOnce(reminder)).isEmpty();
      assertThat(dao.findAllForUser(12)).isEmpty();
      // Same objective, other profile: its own reminder.
      assertThat(dao.wasEmitted(30, "ECHEANCE_OBJECTIF", "OBJECTIF", 6)).isFalse();
    }
  }

  private static void createEmissionRegister(Statement statement) throws Exception {
    statement.execute(
        "CREATE TABLE notification_emise (user_id INTEGER NOT NULL, type TEXT NOT NULL, "
            + "ref_type TEXT NOT NULL, ref_id INTEGER NOT NULL, date_emission TEXT NOT NULL, "
            + "PRIMARY KEY (user_id, type, ref_type, ref_id))");
  }

  private static Notification notification(long userId, boolean read) {
    return new Notification(
        0, userId, "ECHEANCE_OBJECTIF", "Rappel", LocalDateTime.now(), read, null, null, "IN_APP");
  }
}
