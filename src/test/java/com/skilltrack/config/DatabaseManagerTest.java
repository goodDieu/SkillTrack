package com.skilltrack.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.dao.DefiDaoJdbc;
import com.skilltrack.model.Defi;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.ResultSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabaseManagerTest {
  @TempDir Path tempDirectory;

  @Test
  void migratesAndCreatesInitialProfile() throws Exception {
    Path database = Files.createTempFile("skilltrack-test-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      try (ResultSet result =
          manager
              .getConnection()
              .createStatement()
              .executeQuery("SELECT COUNT(*) AS count FROM utilisateur")) {
        assertThat(result.next()).isTrue();
        assertThat(result.getInt("count")).isGreaterThanOrEqualTo(1);
      }
    }
  }

  @Test
  void configuresWalBusyTimeoutAndForeignKeysOnDatabaseConnections() throws Exception {
    Path database = Files.createTempFile("skilltrack-sqlite-settings-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      var connection = manager.getConnection();
      try (var statement = connection.createStatement();
          ResultSet journalMode = statement.executeQuery("PRAGMA journal_mode")) {
        assertThat(journalMode.next()).isTrue();
        assertThat(journalMode.getString(1)).isEqualToIgnoringCase("wal");
      }
      try (var statement = connection.createStatement();
          ResultSet busyTimeout = statement.executeQuery("PRAGMA busy_timeout")) {
        assertThat(busyTimeout.next()).isTrue();
        assertThat(busyTimeout.getInt(1)).isEqualTo(5_000);
      }
      try (var statement = connection.createStatement();
          ResultSet foreignKeys = statement.executeQuery("PRAGMA foreign_keys")) {
        assertThat(foreignKeys.next()).isTrue();
        assertThat(foreignKeys.getInt(1)).isEqualTo(1);
      }
      try (var statement = connection.createStatement();
          ResultSet recapIndex =
              statement.executeQuery(
                  "SELECT 1 FROM sqlite_master WHERE type='index' "
                      + "AND name='idx_notification_weekly_recap'")) {
        assertThat(recapIndex.next()).isTrue();
      }
    }
  }

  @Test
  void challengeQueriesAndDeletesAreScopedToTheRequestedUser() throws Exception {
    Path database = Files.createTempFile("skilltrack-user-scope-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      var connection = manager.getConnection();
      try (var statement = connection.createStatement()) {
        statement.execute(
            "INSERT INTO utilisateur(nom,email,objectif_carriere,date_creation,preferences_json) "
                + "VALUES('Second','second@example.com','','2026-01-01','{}')");
      }
      DefiDaoJdbc dao = new DefiDaoJdbc(connection);
      Defi firstUserChallenge =
          dao.create(Defi.builder().userId(1).titre("First").difficulte(1).build());
      Defi secondUserChallenge =
          dao.create(Defi.builder().userId(2).titre("Second").difficulte(1).build());

      assertThat(dao.findAllForUser(1)).extracting(Defi::titre).containsExactly("First");
      assertThat(dao.findById(1, secondUserChallenge.id())).isEmpty();
      assertThat(dao.delete(1, secondUserChallenge.id())).isFalse();
      assertThat(dao.findById(2, secondUserChallenge.id())).contains(secondUserChallenge);
      assertThat(dao.findById(1, firstUserChallenge.id())).contains(firstUserChallenge);
    }
  }

  @Test
  void challengeWritesSurviveClosingAndReopeningTheDatabase() throws Exception {
    Path database = Files.createTempFile("skilltrack-persistence-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      new DefiDaoJdbc(manager.getConnection())
          .create(
              Defi.builder()
                  .userId(1)
                  .titre("Donnée persistante")
                  .description("Vérification après redémarrage")
                  .categorie("Test")
                  .difficulte(2)
                  .build());
    }

    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      assertThat(new DefiDaoJdbc(manager.getConnection()).findAllForUser(1))
          .extracting(Defi::titre)
          .containsExactly("Donnée persistante");
    }
  }

  @Test
  void appliesScheduledBackupRestoreBeforeOpeningTheDatabase() throws Exception {
    Path database = Files.createTempFile("skilltrack-restore-target-", ".db");
    Path backup = Files.createTempFile("skilltrack-restore-source-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(backup)) {
      manager.initialize();
      new DefiDaoJdbc(manager.getConnection())
          .create(
              Defi.builder()
                  .userId(1)
                  .titre("Depuis la sauvegarde")
                  .description("")
                  .categorie("Test")
                  .difficulte(2)
                  .build());
    }
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      new DefiDaoJdbc(manager.getConnection())
          .create(
              Defi.builder()
                  .userId(1)
                  .titre("À remplacer")
                  .description("")
                  .categorie("Test")
                  .difficulte(1)
                  .build());
      manager.scheduleRestore(backup);
    }

    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      assertThat(new DefiDaoJdbc(manager.getConnection()).findAllForUser(1))
          .extracting(Defi::titre)
          .containsExactly("Depuis la sauvegarde");
    }
  }

  @Test
  void appliesPendingRestoreWhenTargetDatabaseDoesNotExistYet() throws Exception {
    Path database = Files.createTempDirectory("skilltrack-new-restore-").resolve("skilltrack.db");
    Path backup = Files.createTempFile("skilltrack-restore-source-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(backup)) {
      manager.initialize();
      new DefiDaoJdbc(manager.getConnection())
          .create(
              Defi.builder()
                  .userId(1)
                  .titre("Nouvelle installation")
                  .description("")
                  .categorie("Test")
                  .difficulte(1)
                  .build());
    }
    Files.copy(backup, database.resolveSibling(database.getFileName() + ".restore-pending"));

    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      assertThat(new DefiDaoJdbc(manager.getConnection()).findAllForUser(1))
          .extracting(Defi::titre)
          .containsExactly("Nouvelle installation");
    }
  }

  @Test
  void keepsTheExistingDatabaseAndPendingFileWhenRestoreMigrationFails() throws Exception {
    Path directory = Files.createDirectory(tempDirectory.resolve("restore-migration-failure"));
    Path database = directory.resolve("skilltrack.db");
    Path backup = directory.resolve("incompatible.db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      new DefiDaoJdbc(manager.getConnection())
          .create(
              Defi.builder()
                  .userId(1)
                  .titre("Donnée à préserver")
                  .description("")
                  .categorie("Test")
                  .difficulte(1)
                  .build());
    }
    try (var connection = DriverManager.getConnection("jdbc:sqlite:" + backup);
        var statement = connection.createStatement()) {
      statement.execute("CREATE TABLE utilisateur (id INTEGER PRIMARY KEY)");
    }

    Path pending = database.resolveSibling(database.getFileName() + ".restore-pending");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.scheduleRestore(backup);
    }

    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      org.assertj.core.api.Assertions.assertThatThrownBy(manager::initialize)
          .isInstanceOf(java.sql.SQLException.class);
    }
    assertThat(Files.exists(pending)).isTrue();

    Files.delete(pending);
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      assertThat(new DefiDaoJdbc(manager.getConnection()).findAllForUser(1))
          .extracting(Defi::titre)
          .containsExactly("Donnée à préserver");
    }
  }
}
