package com.skilltrack.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** V11: register of emitted notifications, duplicate deadline reminders cleaned on upgrade. */
class NotificationEmissionMigrationTest {
  @TempDir Path tempDirectory;

  @Test
  void upgradeKeepsOneReminderPerObjectiveAndRegistersExistingNotifications() throws Exception {
    Path path = tempDirectory.resolve("skilltrack.db");
    String url = "jdbc:sqlite:" + path;
    Flyway.configure()
        .dataSource(url, null, null)
        .locations("classpath:db/migration")
        .target("10")
        .load()
        .migrate();
    try (Connection connection = DriverManager.getConnection(url);
        Statement statement = connection.createStatement()) {
      // Objective 5: three copies, the oldest read, a later one unread.
      insert(statement, "ECHEANCE_OBJECTIF", "OBJECTIF", 5, 1, "2026-12-01T08:00");
      insert(statement, "ECHEANCE_OBJECTIF", "OBJECTIF", 5, 0, "2026-12-02T08:00");
      insert(statement, "ECHEANCE_OBJECTIF", "OBJECTIF", 5, 1, "2026-12-03T08:00");
      // Objective 6: two read copies.
      insert(statement, "ECHEANCE_OBJECTIF", "OBJECTIF", 6, 1, "2026-12-01T09:00");
      insert(statement, "ECHEANCE_OBJECTIF", "OBJECTIF", 6, 1, "2026-12-02T09:00");
      insert(statement, "RECAP_HEBDO", "SEMAINE", 20_000, 0, "2026-12-07T09:00");
      insert(statement, "INFO", null, null, 0, "2026-12-07T10:00");
    }

    DatabaseManager database = DatabaseManager.forPath(path);
    try {
      database.initialize();
      try (Connection connection = database.openConnection();
          Statement statement = connection.createStatement()) {
        assertThat(
                query(
                    statement,
                    "SELECT ref_id || ':' || lu || ':' || date_creation FROM notification "
                        + "WHERE type='ECHEANCE_OBJECTIF' ORDER BY ref_id"))
            .isEqualTo("5:0:2026-12-01T08:00,6:1:2026-12-01T09:00");
        assertThat(query(statement, "SELECT COUNT(*) FROM notification")).isEqualTo("4");
        assertThat(
                query(
                    statement,
                    "SELECT type || ':' || ref_id FROM notification_emise ORDER BY type, ref_id"))
            .isEqualTo("ECHEANCE_OBJECTIF:5,ECHEANCE_OBJECTIF:6,RECAP_HEBDO:20000");

        // The index now refuses a second reminder for the same objective.
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> insert(statement, "ECHEANCE_OBJECTIF", "OBJECTIF", 5, 0, "2026-12-08T08:00"))
            .isInstanceOf(SQLException.class);
      }
    } finally {
      database.close();
    }
  }

  private static void insert(
      Statement statement, String type, String refType, Integer refId, int read, String date)
      throws SQLException {
    statement.executeUpdate(
        "INSERT INTO notification(user_id,type,message,date_creation,lu,ref_type,ref_id,canal) "
            + "VALUES(1,'"
            + type
            + "','Rappel','"
            + date
            + "',"
            + read
            + ","
            + (refType == null ? "NULL" : "'" + refType + "'")
            + ","
            + (refId == null ? "NULL" : refId)
            + ",'IN_APP')");
  }

  private static String query(Statement statement, String sql) throws SQLException {
    StringBuilder values = new StringBuilder();
    try (ResultSet result = statement.executeQuery(sql)) {
      while (result.next()) {
        if (!values.isEmpty()) values.append(',');
        values.append(result.getString(1));
      }
    }
    return values.toString();
  }
}
