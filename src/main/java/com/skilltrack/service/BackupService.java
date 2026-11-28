package com.skilltrack.service;

import com.skilltrack.config.AppPaths;
import com.skilltrack.config.DatabaseEncryption;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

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
    Path snapshot = null;
    try {
      if (passphrase == null)
        throw new IllegalStateException("A database passphrase is required to create a backup.");
      if (!Files.isRegularFile(source))
        throw new java.io.IOException("Database file does not exist");
      Files.createDirectories(backupDirectory);
      String stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").format(LocalDateTime.now());
      snapshot = Files.createTempFile(backupDirectory, "skilltrack-" + stamp + "-", ".tmp");
      Files.delete(snapshot);
      String snapshotSql =
          "VACUUM INTO '" + snapshot.toAbsolutePath().toString().replace("'", "''") + "'";
      try (var connection = DatabaseEncryption.openEncrypted(source, passphrase);
          var statement = connection.createStatement()) {
        statement.execute(snapshotSql);
      }
      DatabaseEncryption.restrictFilePermissions(snapshot);
      Path destination =
          snapshot.resolveSibling(snapshot.getFileName().toString().replaceFirst("\\.tmp$", ".db"));
      validateBackup(snapshot, passphrase);
      DatabaseEncryption.deleteSidecars(snapshot);
      try {
        Files.move(snapshot, destination, StandardCopyOption.ATOMIC_MOVE);
      } catch (AtomicMoveNotSupportedException exception) {
        Files.move(snapshot, destination);
      }
      rotate();
      return destination;
    } catch (java.io.IOException exception) {
      cleanupSnapshot(snapshot, exception);
      throw new IllegalStateException("Cannot create database backup", exception);
    } catch (java.sql.SQLException exception) {
      cleanupSnapshot(snapshot, exception);
      throw new IllegalStateException("Cannot create database backup", exception);
    } catch (RuntimeException exception) {
      cleanupSnapshot(snapshot, exception);
      throw exception;
    }
  }

  private void cleanupSnapshot(Path snapshot, Exception cause) {
    if (snapshot == null) return;
    try {
      Files.deleteIfExists(snapshot);
      DatabaseEncryption.deleteSidecars(snapshot);
    } catch (java.io.IOException exception) {
      cause.addSuppressed(exception);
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
      throw new IllegalArgumentException("Le fichier de sauvegarde est introuvable.");
    if (passphrase != null) {
      try {
        DatabaseEncryption.validateEncryptedDatabase(normalizedBackup, passphrase);
        return;
      } catch (IllegalArgumentException exception) {
        throw exception;
      } catch (Exception exception) {
        throw new IllegalArgumentException(
            "Impossible de valider la sauvegarde chiffrée SkillTrack.", exception);
      }
    }
    try {
      Class.forName("org.sqlite.JDBC");
      try (var connection =
              java.sql.DriverManager.getConnection("jdbc:sqlite:" + normalizedBackup);
          var statement = connection.createStatement();
          var result = statement.executeQuery("PRAGMA integrity_check")) {
        if (!result.next() || !"ok".equalsIgnoreCase(result.getString(1)))
          throw new IllegalArgumentException("La sauvegarde SQLite est endommagée.");
        try (var tables =
            connection.getMetaData().getTables(null, null, "utilisateur", new String[] {"TABLE"})) {
          if (!tables.next())
            throw new IllegalArgumentException("Ce fichier ne contient pas une base SkillTrack.");
        }
      }
    } catch (IllegalArgumentException exception) {
      throw exception;
    } catch (Exception exception) {
      throw new IllegalArgumentException(
          "Impossible de valider la sauvegarde SkillTrack.", exception);
    }
  }
}
