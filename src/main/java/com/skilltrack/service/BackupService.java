package com.skilltrack.service;

import com.skilltrack.config.AppPaths;
import com.skilltrack.config.DatabaseEncryption;
import com.skilltrack.config.PrivateFilePermissions;
import com.skilltrack.util.ValidationException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

public final class BackupService {
  private static final int RETENTION_DAYS = 30;
  private final Path source;
  private final Path backupDirectory;
  private final String passphrase;

  public BackupService(Path source) {
    this(source, AppPaths.dataDirectory().resolve("backups"), null);
  }

  public BackupService(Path source, Path backupDirectory) {
    this(source, backupDirectory, null);
  }

  public BackupService(Path source, Path backupDirectory, String passphrase) {
    this.source = source;
    this.backupDirectory = backupDirectory;
    this.passphrase = passphrase;
  }

  public Path createBackup() {
    Path stageDir = null;
    Path snapshot = null;
    try {
      if (passphrase == null)
        throw new IllegalStateException("A database passphrase is required to create a backup.");
      DatabaseEncryption.validatePassphraseText(passphrase);
      if (!Files.isRegularFile(source))
        throw new java.io.IOException("Database file does not exist");
      Files.createDirectories(backupDirectory);
      PrivateFilePermissions.restrictDirectory(backupDirectory);

      // Private 0700 staging directory eliminates the delete-then-VACUUM TOCTOU race.
      stageDir = Files.createTempDirectory(backupDirectory, ".skilltrack-stage-");
      PrivateFilePermissions.restrictDirectory(stageDir);
      String stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").format(LocalDateTime.now());
      String uniqueId = UUID.randomUUID().toString().substring(0, 8);
      snapshot = stageDir.resolve("skilltrack-" + stamp + "-" + uniqueId + ".tmp");

      String snapshotSql =
          "VACUUM INTO '" + snapshot.toAbsolutePath().toString().replace("'", "''") + "'";
      try (var connection = DatabaseEncryption.openEncrypted(source, passphrase);
          var statement = connection.createStatement()) {
        statement.execute(snapshotSql);
      }
      DatabaseEncryption.restrictFilePermissions(snapshot);
      validateBackup(snapshot, passphrase);
      DatabaseEncryption.deleteSidecars(snapshot);

      Path destination = backupDirectory.resolve("skilltrack-" + stamp + "-" + uniqueId + ".db");
      try {
        Files.move(snapshot, destination, StandardCopyOption.ATOMIC_MOVE);
      } catch (AtomicMoveNotSupportedException exception) {
        Files.move(snapshot, destination);
      }
      DatabaseEncryption.restrictFilePermissions(destination);
      rotate();
      return destination;
    } catch (java.io.IOException exception) {
      cleanupSnapshot(snapshot, stageDir, exception);
      throw new IllegalStateException("Cannot create database backup", exception);
    } catch (java.sql.SQLException exception) {
      cleanupSnapshot(snapshot, stageDir, exception);
      throw new IllegalStateException("Cannot create database backup", exception);
    } catch (RuntimeException exception) {
      cleanupSnapshot(snapshot, stageDir, exception);
      throw exception;
    } finally {
      if (stageDir != null) {
        try {
          Files.deleteIfExists(stageDir);
        } catch (java.io.IOException ignored) {
          // Best-effort staging dir cleanup.
        }
      }
    }
  }

  private void cleanupSnapshot(Path snapshot, Path stageDir, Exception cause) {
    if (snapshot != null) {
      try {
        Files.deleteIfExists(snapshot);
        DatabaseEncryption.deleteSidecars(snapshot);
      } catch (java.io.IOException exception) {
        cause.addSuppressed(exception);
      }
    }
    if (stageDir != null) {
      try {
        Files.deleteIfExists(stageDir);
      } catch (java.io.IOException exception) {
        cause.addSuppressed(exception);
      }
    }
  }

  private void rotate() throws java.io.IOException {
    long cutoffMillis =
        LocalDateTime.now()
            .minusDays(RETENTION_DAYS)
            .atZone(java.time.ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli();
    List<Path> paths;
    try (var stream = Files.list(backupDirectory)) {
      paths = stream.toList();
    }
    for (Path path : paths) {
      if (path.getFileName().toString().endsWith(".db")
          && Files.getLastModifiedTime(path).toMillis() < cutoffMillis) {
        Files.deleteIfExists(path);
      }
    }
  }

  public List<Path> backups() throws java.io.IOException {
    if (!Files.isDirectory(backupDirectory)) return List.of();
    try (var stream = Files.list(backupDirectory)) {
      return stream
          .filter(path -> path.toString().endsWith(".db"))
          .sorted(java.util.Comparator.reverseOrder())
          .toList();
    }
  }

  public static void validateBackup(Path backup) {
    validateBackup(backup, null);
  }

  public static void validateBackup(Path backup, String passphrase) {
    Path normalizedBackup = backup.toAbsolutePath().normalize();
    if (!Files.isRegularFile(normalizedBackup))
      throw new IllegalArgumentException(
          ValidationException.localized("validation.backup.missing"));
    if (passphrase != null) {
      try {
        if (DatabaseEncryption.isPlaintextDatabase(normalizedBackup)) {
          throw new IllegalArgumentException(
              ValidationException.localized("validation.backup.notEncrypted"));
        }
        DatabaseEncryption.validateEncryptedDatabase(normalizedBackup, passphrase);
        return;
      } catch (java.io.IOException | java.sql.SQLException exception) {
        throw new IllegalArgumentException(
            ValidationException.localized("validation.backup.passphrase"), exception);
      }
    }
    try (var connection = DatabaseEncryption.openPlaintext(normalizedBackup);
        var statement = connection.createStatement()) {
      try (var result = statement.executeQuery("PRAGMA integrity_check")) {
        if (!result.next() || !"ok".equalsIgnoreCase(result.getString(1))) {
          throw new IllegalArgumentException(
              ValidationException.localized("validation.backup.corrupted"));
        }
      }
      try (var tables =
          connection.getMetaData().getTables(null, null, "utilisateur", new String[] {"TABLE"})) {
        if (!tables.next())
          throw new IllegalArgumentException(
              ValidationException.localized("validation.backup.noProfile"));
      }
    } catch (java.sql.SQLException exception) {
      throw new IllegalArgumentException(
          ValidationException.localized("validation.backup.invalid"), exception);
    }
  }
}
