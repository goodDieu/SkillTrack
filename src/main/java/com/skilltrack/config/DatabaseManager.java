package com.skilltrack.config;

import com.skilltrack.util.ValidationException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Arrays;
import org.flywaydb.core.Flyway;
import org.sqlite.SQLiteConfig;

public final class DatabaseManager implements AutoCloseable {
  private static DatabaseManager instance;
  private final java.nio.file.Path databasePath;
  private final java.nio.file.Path backupDirectory;
  private final char[] passphrase;
  private Connection connection;
  private volatile boolean closed;

  private DatabaseManager(
      java.nio.file.Path databasePath, java.nio.file.Path backupDirectory, char[] passphrase) {
    this.databasePath = databasePath;
    this.backupDirectory = backupDirectory;
    this.passphrase = passphrase == null ? null : passphrase.clone();
  }

  public static synchronized DatabaseManager getInstance() {
    if (instance == null || instance.closed)
      throw new IllegalStateException("The SkillTrack database has not been unlocked.");
    return instance;
  }

  public static synchronized DatabaseManager getInstance(char[] passphrase) {
    if (instance == null || instance.closed) {
      AppPaths.ensureDirectories();
      DatabaseEncryption.validatePassphrase(passphrase);
      instance =
          new DatabaseManager(
              AppPaths.databaseFile(), AppPaths.dataDirectory().resolve("backups"), passphrase);
    }
    return instance;
  }

  /** Whether no unlocked database is available: never opened, or closed (application exit). */
  public static synchronized boolean isClosedOrAbsent() {
    return instance == null || instance.closed;
  }

  public static synchronized DatabaseManager forPath(java.nio.file.Path path) {
    return new DatabaseManager(path, path.toAbsolutePath().getParent().resolve("backups"), null);
  }

  public static synchronized DatabaseManager forEncryptedPath(
      java.nio.file.Path path, char[] passphrase) {
    DatabaseEncryption.validatePassphrase(passphrase);
    return new DatabaseManager(
        path, path.toAbsolutePath().getParent().resolve("backups"), passphrase);
  }

  public synchronized void initialize() throws SQLException {
    ensureOpen();
    migrateLegacyData();
    PendingRestore pendingRestore = applyPendingRestore();
    try {
      deduplicateWeeklyRecapBeforeV7();
      var dataSource =
          DatabaseEncryption.dataSource(
              databasePath,
              passphrase == null
                  ? DatabaseEncryption.plaintextConfig()
                  : DatabaseEncryption.encryptedConfig(new String(passphrase)));
      Flyway.configure()
          .dataSource(dataSource)
          .locations("classpath:db/migration")
          .load()
          .migrate();
      restrictEncryptedDatabasePermissions();
      connection = openConnection();
    } catch (Exception exception) {
      rollbackPendingRestore(pendingRestore, exception);
      if (exception instanceof SQLException sqlException) throw sqlException;
      throw new SQLException("Cannot initialize SkillTrack database", exception);
    }

    if (pendingRestore != null) {
      try {
        java.nio.file.Files.deleteIfExists(pendingRestore.pendingPath());
      } catch (java.io.IOException exception) {
        rollbackPendingRestore(pendingRestore, exception);
        throw new SQLException("Cannot finalize scheduled SkillTrack restore", exception);
      }
      try {
        java.nio.file.Files.deleteIfExists(pendingRestore.safetyCopy());
      } catch (java.io.IOException exception) {
        if (connection != null) {
          try {
            connection.close();
          } catch (SQLException closeException) {
            exception.addSuppressed(closeException);
          }
          connection = null;
        }
        throw new SQLException("Cannot remove pre-restore safety copy", exception);
      }
    }
  }

  /**
   * Deduplicates pre-V7 RECAP_HEBDO rows before Flyway executes V7's UNIQUE index creation,
   * avoiding startup upgrade crashes without altering V7's Flyway checksum for already-migrated
   * DBs.
   */
  private void deduplicateWeeklyRecapBeforeV7() throws SQLException {
    if (!java.nio.file.Files.isRegularFile(databasePath)) return;
    try (Connection conn = openConnection()) {
      boolean hasNotificationTable;
      try (var tables =
          conn.getMetaData().getTables(null, null, "notification", new String[] {"TABLE"})) {
        hasNotificationTable = tables.next();
      }
      if (!hasNotificationTable) return;

      boolean v7Applied = false;
      boolean hasFlywayHistory;
      try (var tables =
          conn.getMetaData()
              .getTables(null, null, "flyway_schema_history", new String[] {"TABLE"})) {
        hasFlywayHistory = tables.next();
      }
      if (hasFlywayHistory) {
        try (var ps =
                conn.prepareStatement(
                    "SELECT 1 FROM flyway_schema_history WHERE version='7' AND success=1 LIMIT 1");
            var rs = ps.executeQuery()) {
          v7Applied = rs.next();
        }
      }
      if (v7Applied) return;

      try (var stmt = conn.createStatement()) {
        stmt.executeUpdate(
            "DELETE FROM notification "
                + "WHERE type = 'RECAP_HEBDO' AND ref_type = 'SEMAINE' "
                + "AND id NOT IN ("
                + "  SELECT MIN(id) FROM notification "
                + "  WHERE type = 'RECAP_HEBDO' AND ref_type = 'SEMAINE' "
                + "  GROUP BY user_id, ref_id"
                + ")");
      }
      conn.commit();
    }
  }

  public synchronized void scheduleRestore(java.nio.file.Path backup) {
    ensureOpen();
    com.skilltrack.service.BackupService.validateBackup(backup, passphraseString());
    java.nio.file.Path pending = pendingRestorePath();
    java.nio.file.Path staged = null;
    try {
      java.nio.file.Files.createDirectories(pending.getParent());
      staged =
          java.nio.file.Files.createTempFile(pending.getParent(), "skilltrack-restore-", ".tmp");
      DatabaseEncryption.restrictFilePermissions(staged);
      java.nio.file.Files.copy(
          backup.toAbsolutePath(), staged, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      com.skilltrack.service.BackupService.validateBackup(staged, passphraseString());
      try {
        java.nio.file.Files.move(
            staged,
            pending,
            java.nio.file.StandardCopyOption.ATOMIC_MOVE,
            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
        java.nio.file.Files.move(
            staged, pending, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      }
      DatabaseEncryption.restrictFilePermissions(pending);
    } catch (java.io.IOException exception) {
      throw new IllegalStateException("Cannot stage database restore", exception);
    } finally {
      if (staged != null) {
        try {
          java.nio.file.Files.deleteIfExists(staged);
        } catch (java.io.IOException exception) {
          throw new IllegalStateException("Cannot remove staged database restore", exception);
        }
      }
    }
  }

  public synchronized Connection getConnection() throws SQLException {
    ensureOpen();
    if (connection == null || connection.isClosed()) connection = openConnection();
    return connection;
  }

  public synchronized void restoreFrom(java.nio.file.Path backup) throws SQLException {
    ensureOpen();
    java.nio.file.Path normalizedBackup = backup.toAbsolutePath().normalize();
    java.nio.file.Path normalizedDatabase = databasePath.toAbsolutePath().normalize();
    if (normalizedBackup.equals(normalizedDatabase))
      throw new IllegalArgumentException(
          ValidationException.localized("validation.backup.sameDatabase"));
    com.skilltrack.service.BackupService.validateBackup(normalizedBackup, passphraseString());
    java.nio.file.Path safetyCopy;
    try {
      if (connection != null && !connection.isClosed()) connection.close();
      connection = null;
      checkpointDatabase(normalizedDatabase);
      safetyCopy =
          java.nio.file.Files.createTempFile(
              normalizedDatabase.getParent(), "skilltrack-before-restore-", ".db");
      DatabaseEncryption.restrictFilePermissions(safetyCopy);
      java.nio.file.Files.copy(
          normalizedDatabase, safetyCopy, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    } catch (java.io.IOException exception) {
      throw new IllegalStateException("Cannot create pre-restore safety copy", exception);
    }

    try {
      if (connection != null && !connection.isClosed()) connection.close();
      connection = null;
      // Clear any stale scheduled restore so initialize() cannot clobber this explicit restore.
      java.nio.file.Files.deleteIfExists(pendingRestorePath());
      deleteDatabaseSidecars(normalizedDatabase);
      java.nio.file.Files.copy(
          normalizedBackup, normalizedDatabase, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      initialize();
    } catch (Exception restoreException) {
      try {
        if (connection != null && !connection.isClosed()) connection.close();
        connection = null;
        deleteDatabaseSidecars(normalizedDatabase);
        java.nio.file.Files.copy(
            safetyCopy, normalizedDatabase, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        initialize();
      } catch (Exception rollbackException) {
        restoreException.addSuppressed(rollbackException);
      }
      throw new IllegalStateException("Cannot restore SkillTrack backup", restoreException);
    } finally {
      try {
        java.nio.file.Files.deleteIfExists(safetyCopy);
        deleteDatabaseSidecars(safetyCopy);
      } catch (java.io.IOException exception) {
        throw new IllegalStateException("Cannot remove pre-restore safety copy", exception);
      }
    }
  }

  public synchronized void restoreFromEncryptedBackup(
      java.nio.file.Path backup, char[] backupPassphrase) {
    ensureOpen();
    DatabaseEncryption.validatePassphrase(backupPassphrase);
    if (passphrase == null) {
      throw new IllegalStateException("Encrypted backup restore requires an encrypted database.");
    }
    DatabaseEncryption.validatePassphrase(passphrase);

    java.nio.file.Path normalizedBackup = backup.toAbsolutePath().normalize();
    java.nio.file.Path normalizedDatabase = databasePath.toAbsolutePath().normalize();
    if (normalizedBackup.equals(normalizedDatabase)) {
      throw new IllegalArgumentException(
          ValidationException.localized("validation.backup.sameDatabase"));
    }

    java.nio.file.Path stageDir = null;
    java.nio.file.Path staged = null;
    Exception failure = null;
    try {
      String sourcePassphrase = new String(backupPassphrase);
      com.skilltrack.service.BackupService.validateBackup(normalizedBackup, sourcePassphrase);
      stageDir =
          java.nio.file.Files.createTempDirectory(
              normalizedDatabase.getParent(), ".skilltrack-portable-");
      PrivateFilePermissions.restrictDirectory(stageDir);
      staged = stageDir.resolve("portable-restore.db");
      java.nio.file.Files.copy(
          normalizedBackup, staged, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      DatabaseEncryption.restrictFilePermissions(staged);
      try (Connection imported = DatabaseEncryption.openEncrypted(staged, sourcePassphrase);
          var statement = imported.createStatement()) {
        statement.execute("PRAGMA journal_mode=DELETE");
        statement.execute("PRAGMA rekey='" + passphraseString().replace("'", "''") + "'");
      }
      DatabaseEncryption.validateEncryptedDatabase(staged, passphraseString());
      restoreFrom(staged);
    } catch (Exception exception) {
      failure = exception;
      throw new IllegalStateException("Cannot restore portable SkillTrack backup", exception);
    } finally {
      if (staged != null) {
        try {
          java.nio.file.Files.deleteIfExists(staged);
          DatabaseEncryption.deleteSidecars(staged);
        } catch (java.io.IOException cleanupException) {
          if (failure != null) failure.addSuppressed(cleanupException);
          else
            throw new IllegalStateException(
                "Cannot remove temporary portable restore database", cleanupException);
        }
      }
      if (stageDir != null) {
        try {
          java.nio.file.Files.deleteIfExists(stageDir);
        } catch (java.io.IOException ignored) {
          // Best-effort staging dir cleanup.
        }
      }
    }
  }

  public synchronized Connection openConnection() throws SQLException {
    ensureOpen();
    Connection result;
    if (passphrase == null) {
      SQLiteConfig config = new SQLiteConfig();
      config.enforceForeignKeys(true);
      config.setBusyTimeout(5_000);
      config.setJournalMode(SQLiteConfig.JournalMode.WAL);
      result = DriverManager.getConnection("jdbc:sqlite:" + databasePath, config.toProperties());
    } else {
      result = DatabaseEncryption.openEncrypted(databasePath, new String(passphrase));
    }
    result.setAutoCommit(false);
    return result;
  }

  private void ensureOpen() {
    if (closed) {
      throw new IllegalStateException("The SkillTrack database manager has been closed.");
    }
  }

  private PendingRestore applyPendingRestore() throws SQLException {
    java.nio.file.Path pending = pendingRestorePath();
    if (!java.nio.file.Files.exists(pending)) return null;
    java.nio.file.Path database = databasePath.toAbsolutePath();
    boolean databaseExisted = java.nio.file.Files.exists(database);
    java.nio.file.Path safetyCopy;
    try {
      if (databaseExisted) checkpointDatabase(database);
      safetyCopy =
          java.nio.file.Files.createTempFile(
              database.getParent(), "skilltrack-before-restore-", ".db");
      if (java.nio.file.Files.exists(database)) {
        java.nio.file.Files.copy(
            database, safetyCopy, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      }
      if (databaseExisted) DatabaseEncryption.restrictFilePermissions(safetyCopy);
    } catch (java.io.IOException exception) {
      throw new SQLException("Cannot create pre-restore safety copy", exception);
    }
    try {
      deleteDatabaseSidecars(database);
      java.nio.file.Files.copy(
          pending, database, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      com.skilltrack.service.BackupService.validateBackup(database, passphraseString());
      return new PendingRestore(pending, safetyCopy, database, databaseExisted);
    } catch (Exception restoreException) {
      rollbackPendingRestore(
          new PendingRestore(pending, safetyCopy, database, databaseExisted), restoreException);
      throw new SQLException("Cannot apply scheduled SkillTrack restore", restoreException);
    }
  }

  private void rollbackPendingRestore(PendingRestore pendingRestore, Exception cause) {
    if (pendingRestore == null) return;
    try {
      deleteDatabaseSidecars(pendingRestore.database());
      if (connection != null && !connection.isClosed()) connection.close();
      connection = null;
      if (pendingRestore.databaseExisted()) {
        java.nio.file.Files.copy(
            pendingRestore.safetyCopy(),
            pendingRestore.database(),
            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      } else {
        java.nio.file.Files.deleteIfExists(pendingRestore.database());
      }
    } catch (Exception rollbackException) {
      cause.addSuppressed(rollbackException);
    }
    try {
      java.nio.file.Files.deleteIfExists(pendingRestore.safetyCopy());
      deleteDatabaseSidecars(pendingRestore.safetyCopy());
    } catch (java.io.IOException cleanupException) {
      cause.addSuppressed(cleanupException);
    }
  }

  private record PendingRestore(
      java.nio.file.Path pendingPath,
      java.nio.file.Path safetyCopy,
      java.nio.file.Path database,
      boolean databaseExisted) {}

  private java.nio.file.Path pendingRestorePath() {
    return databasePath.resolveSibling(databasePath.getFileName() + ".restore-pending");
  }

  private void checkpointDatabase(java.nio.file.Path path) throws SQLException {
    try (Connection opened =
            passphrase == null
                ? DatabaseEncryption.openPlaintext(path)
                : DatabaseEncryption.openEncrypted(path, new String(passphrase));
        var statement = opened.createStatement();
        var result = statement.executeQuery("PRAGMA wal_checkpoint(TRUNCATE)")) {
      if (result.next() && result.getInt(1) != 0) {
        throw new SQLException("Cannot checkpoint the SkillTrack database before restore.");
      }
    }
  }

  private void deleteDatabaseSidecars(java.nio.file.Path path) throws java.io.IOException {
    java.nio.file.Files.deleteIfExists(java.nio.file.Path.of(path + "-wal"));
    java.nio.file.Files.deleteIfExists(java.nio.file.Path.of(path + "-shm"));
    java.nio.file.Files.deleteIfExists(java.nio.file.Path.of(path + "-journal"));
  }

  public synchronized java.nio.file.Path createBackup() {
    ensureOpen();
    return new com.skilltrack.service.BackupService(
            databasePath, backupDirectory, passphraseString())
        .createBackup();
  }

  public synchronized void forgetPassphrase() throws SQLException {
    close();
  }

  private String passphraseString() {
    return passphrase == null ? null : new String(passphrase);
  }

  private void restrictEncryptedDatabasePermissions() throws java.io.IOException {
    if (passphrase == null) return;
    for (String suffix : new String[] {"", "-wal", "-shm", "-journal"}) {
      java.nio.file.Path file = java.nio.file.Path.of(databasePath + suffix);
      if (java.nio.file.Files.exists(file)) DatabaseEncryption.restrictFilePermissions(file);
    }
  }

  private void migrateLegacyData() throws SQLException {
    if (passphrase == null) return;
    try {
      java.nio.file.Path pendingRestore = pendingRestorePath();
      if (DatabaseEncryption.isPlaintextDatabase(pendingRestore)) {
        com.skilltrack.service.BackupService.validateBackup(pendingRestore);
        DatabaseEncryption.encryptLegacyBackup(pendingRestore, new String(passphrase));
      }
      if (DatabaseEncryption.isPlaintextDatabase(databasePath)) {
        DatabaseEncryption.encryptLegacyDatabase(databasePath, new String(passphrase));
      }
      if (!java.nio.file.Files.isDirectory(backupDirectory)) return;
      java.util.List<java.nio.file.Path> encryptedBackups = new java.util.ArrayList<>();
      try (var backups = java.nio.file.Files.list(backupDirectory)) {
        java.util.List<java.nio.file.Path> managedBackups =
            backups.filter(path -> path.toString().endsWith(".db")).toList();
        for (java.nio.file.Path backup : managedBackups) {
          if (DatabaseEncryption.isPlaintextDatabase(backup)) {
            com.skilltrack.service.BackupService.validateBackup(backup);
            DatabaseEncryption.encryptLegacyBackup(backup, new String(passphrase));
          }
          encryptedBackups.add(backup);
        }
      }
      if (!java.nio.file.Files.exists(databasePath) && !encryptedBackups.isEmpty()) {
        boolean unlockedBackup = false;
        IllegalArgumentException validationFailure = null;
        for (java.nio.file.Path backup : encryptedBackups) {
          try {
            com.skilltrack.service.BackupService.validateBackup(backup, new String(passphrase));
            unlockedBackup = true;
            break;
          } catch (IllegalArgumentException exception) {
            if (validationFailure == null) validationFailure = exception;
            else validationFailure.addSuppressed(exception);
          }
        }
        if (!unlockedBackup) {
          throw new SQLException(
              "The passphrase does not unlock any existing SkillTrack backup.", validationFailure);
        }
      }
    } catch (Exception exception) {
      throw new SQLException("Cannot encrypt existing SkillTrack database or backups", exception);
    }
  }

  @Override
  public synchronized void close() throws SQLException {
    try {
      closed = true;
      if (connection != null && !connection.isClosed()) connection.close();
      connection = null;
    } finally {
      if (passphrase != null) Arrays.fill(passphrase, '\0');
      synchronized (DatabaseManager.class) {
        if (instance == this) instance = null;
      }
    }
  }
}
