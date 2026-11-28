package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skilltrack.config.DatabaseEncryption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BackupServiceTest {
  private static final String PASSPHRASE = "a strong test phrase 2026";

  @TempDir Path tempDirectory;

  @Test
  void createsBackupsAndRotatesFilesOlderThanRetentionPeriod() throws Exception {
    Path database = tempDirectory.resolve("skilltrack.db");
    Path backupDirectory = tempDirectory.resolve("backups");
    try (var connection = DatabaseEncryption.openEncrypted(database, PASSPHRASE);
        var statement = connection.createStatement()) {
      statement.execute("CREATE TABLE utilisateur(value TEXT)");
      statement.execute("INSERT INTO utilisateur VALUES('database snapshot')");
    }
    BackupService service = new BackupService(database, backupDirectory, PASSPHRASE);

    Path oldBackup = service.createBackup();
    Files.setLastModifiedTime(oldBackup, FileTime.from(Instant.now().minus(31, ChronoUnit.DAYS)));
    Path currentBackup = service.createBackup();

    try (var connection = DatabaseEncryption.openEncrypted(currentBackup, PASSPHRASE);
        var statement = connection.createStatement();
        var result = statement.executeQuery("SELECT value FROM utilisateur")) {
      assertThat(result.next()).isTrue();
      assertThat(result.getString(1)).isEqualTo("database snapshot");
    }
    assertThat(service.backups()).containsExactly(currentBackup);
  }

  @Test
  void createsConsistentSnapshotWhileAnotherConnectionHasUncommittedChanges() throws Exception {
    Path database = tempDirectory.resolve("concurrent.db");
    try (var connection = DatabaseEncryption.openEncrypted(database, PASSPHRASE);
        var statement = connection.createStatement()) {
      statement.execute("CREATE TABLE utilisateur(value TEXT)");
      statement.execute("INSERT INTO utilisateur VALUES('committed')");
    }
    try (var writer = DatabaseEncryption.openEncrypted(database, PASSPHRASE);
        var statement = writer.createStatement()) {
      writer.setAutoCommit(false);
      statement.execute("INSERT INTO utilisateur VALUES('uncommitted')");

      Path backup =
          new BackupService(database, tempDirectory.resolve("backups"), PASSPHRASE).createBackup();
      BackupService.validateBackup(backup, PASSPHRASE);
      try (var snapshot = DatabaseEncryption.openEncrypted(backup, PASSPHRASE);
          var snapshotStatement = snapshot.createStatement();
          var result = snapshotStatement.executeQuery("SELECT COUNT(*) FROM utilisateur")) {
        assertThat(result.next()).isTrue();
        assertThat(result.getInt(1)).isEqualTo(1);
      }

      writer.rollback();
    }
  }

  @Test
  void removesIncompleteBackupWhenCopyFails() throws Exception {
    Path backupDirectory = tempDirectory.resolve("backups");
    BackupService service =
        new BackupService(tempDirectory.resolve("missing.db"), backupDirectory, PASSPHRASE);

    assertThatThrownBy(service::createBackup).isInstanceOf(IllegalStateException.class);
    assertThat(backupDirectory).doesNotExist();
  }

  @Test
  void refusesToCreateUnencryptedBackups() {
    BackupService service = new BackupService(tempDirectory.resolve("db.db"));

    assertThatThrownBy(service::createBackup)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("passphrase");
  }
}
