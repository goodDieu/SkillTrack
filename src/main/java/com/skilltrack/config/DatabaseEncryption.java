package com.skilltrack.config;

import com.skilltrack.util.ValidationException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.EnumSet;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteConfig.JournalMode;
import org.sqlite.SQLiteDataSource;
import org.sqlite.mc.SQLiteMCConfig;
import org.sqlite.mc.SQLiteMCSqlCipherConfig;

public final class DatabaseEncryption {
  private static final byte[] SQLITE_HEADER =
      "SQLite format 3\0".getBytes(StandardCharsets.US_ASCII);
  private static final int MINIMUM_PASSPHRASE_LENGTH = 14;

  private DatabaseEncryption() {}

  public static void validatePassphrase(char[] passphrase) {
    if (passphrase == null || passphrase.length < MINIMUM_PASSPHRASE_LENGTH) {
      throw new IllegalArgumentException(
          ValidationException.localized("validation.passphrase.length"));
    }
    for (char c : passphrase) {
      if (c == '\0' || Character.isISOControl(c)) {
        throw new IllegalArgumentException(
            ValidationException.localized("validation.passphrase.control"));
      }
    }
  }

  public static void validatePassphraseText(String passphrase) {
    if (passphrase == null || passphrase.length() < MINIMUM_PASSPHRASE_LENGTH) {
      throw new IllegalArgumentException(
          ValidationException.localized("validation.passphrase.length"));
    }
    for (int i = 0; i < passphrase.length(); i++) {
      char c = passphrase.charAt(i);
      if (c == '\0' || Character.isISOControl(c)) {
        throw new IllegalArgumentException(
            ValidationException.localized("validation.passphrase.control"));
      }
    }
  }

  public static boolean isPlaintextDatabase(Path path) throws IOException {
    if (!Files.isRegularFile(path) || Files.size(path) < SQLITE_HEADER.length) return false;
    byte[] header = new byte[SQLITE_HEADER.length];
    try (var input = Files.newInputStream(path)) {
      if (input.readNBytes(header, 0, header.length) != header.length) return false;
    }
    return java.util.Arrays.equals(header, SQLITE_HEADER);
  }

  public static SQLiteMCConfig encryptedConfig(String passphrase) {
    validatePassphraseText(passphrase);
    SQLiteMCConfig config = SQLiteMCSqlCipherConfig.getV4Defaults().withKey(passphrase).build();
    configure(config);
    return config;
  }

  public static SQLiteMCConfig plaintextConfig() {
    SQLiteMCConfig config = SQLiteMCSqlCipherConfig.getV4Defaults().build();
    configure(config);
    return config;
  }

  private static void configure(SQLiteConfig config) {
    config.enforceForeignKeys(true);
    config.setBusyTimeout(5_000);
    config.setJournalMode(JournalMode.WAL);
  }

  public static Connection openEncrypted(Path database, String passphrase) throws SQLException {
    return dataSource(database, encryptedConfig(passphrase)).getConnection();
  }

  public static Connection openPlaintext(Path database) throws SQLException {
    return dataSource(database, plaintextConfig()).getConnection();
  }

  public static SQLiteDataSource dataSource(Path database, SQLiteConfig config) {
    SQLiteDataSource dataSource = new SQLiteDataSource(config);
    dataSource.setUrl("jdbc:sqlite:" + database.toAbsolutePath());
    return dataSource;
  }

  public static void encryptLegacyDatabase(Path database, String passphrase) throws Exception {
    validatePassphraseText(passphrase);
    Path absoluteDatabase = database.toAbsolutePath().normalize();
    Path parent = absoluteDatabase.getParent();
    Path stageDir = Files.createTempDirectory(parent, ".skilltrack-encrypt-");
    PrivateFilePermissions.restrictDirectory(stageDir);
    Path snapshot = stageDir.resolve("migration-snapshot.db");
    Path staged = stageDir.resolve("encrypted-staged.db");
    try {
      String snapshotSql =
          "VACUUM INTO '" + snapshot.toAbsolutePath().toString().replace("'", "''") + "'";
      try (Connection source = openPlaintext(absoluteDatabase);
          Statement statement = source.createStatement()) {
        statement.execute(snapshotSql);
        statement.execute("PRAGMA wal_checkpoint(TRUNCATE)");
      }
      restrictFilePermissions(snapshot);
      Files.copy(snapshot, staged);
      restrictFilePermissions(staged);
      try (Connection connection = openPlaintext(staged);
          Statement statement = connection.createStatement()) {
        statement.execute("PRAGMA journal_mode=DELETE");
        statement.execute("PRAGMA rekey='" + passphrase.replace("'", "''") + "'");
      }
      validateEncryptedDatabase(staged, passphrase);
      moveReplacing(staged, absoluteDatabase);
      deleteSidecars(absoluteDatabase);
      restrictFilePermissions(absoluteDatabase);
    } finally {
      deleteTemporaryDatabases(staged, snapshot);
      deleteDirectoryQuietly(stageDir);
    }
  }

  public static void encryptLegacyBackup(Path backup, String passphrase) throws Exception {
    validatePassphraseText(passphrase);
    Path absoluteBackup = backup.toAbsolutePath().normalize();
    Path stageDir = Files.createTempDirectory(absoluteBackup.getParent(), ".skilltrack-bkp-");
    PrivateFilePermissions.restrictDirectory(stageDir);
    Path staged = stageDir.resolve("backup-staged.db");
    try {
      Files.copy(absoluteBackup, staged, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      restrictFilePermissions(staged);
      try (Connection connection = openPlaintext(staged);
          Statement statement = connection.createStatement()) {
        statement.execute("PRAGMA journal_mode=DELETE");
        statement.execute("PRAGMA rekey='" + passphrase.replace("'", "''") + "'");
      }
      validateEncryptedDatabase(staged, passphrase);
      moveReplacing(staged, absoluteBackup);
      deleteSidecars(absoluteBackup);
      restrictFilePermissions(absoluteBackup);
    } finally {
      deleteTemporaryDatabases(staged);
      deleteDirectoryQuietly(stageDir);
    }
  }

  public static void validateEncryptedDatabase(Path database, String passphrase)
      throws SQLException {
    try (Connection connection = openEncrypted(database, passphrase);
        Statement statement = connection.createStatement()) {
      try (var result = statement.executeQuery("PRAGMA integrity_check")) {
        if (!result.next() || !"ok".equalsIgnoreCase(result.getString(1))) {
          throw new SQLException(ValidationException.localized("validation.database.corrupted"));
        }
      }
      try (var tables =
          connection.getMetaData().getTables(null, null, "utilisateur", new String[] {"TABLE"})) {
        if (!tables.next())
          throw new SQLException(ValidationException.localized("validation.database.noProfile"));
      }
    }
  }

  private static void moveReplacing(Path source, Path destination) throws IOException {
    try {
      Files.move(
          source,
          destination,
          java.nio.file.StandardCopyOption.ATOMIC_MOVE,
          java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
      Files.move(source, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }
  }

  public static void deleteSidecars(Path database) throws IOException {
    IOException failure = null;
    for (String suffix : new String[] {"-wal", "-shm", "-journal"}) {
      try {
        Files.deleteIfExists(Path.of(database + suffix));
      } catch (IOException exception) {
        if (failure == null) failure = exception;
        else failure.addSuppressed(exception);
      }
    }
    if (failure != null) throw failure;
  }

  private static void deleteTemporaryDatabases(Path... databases) throws IOException {
    IOException failure = null;
    for (Path database : databases) {
      if (database == null) continue;
      try {
        Files.deleteIfExists(database);
        deleteSidecars(database);
      } catch (IOException exception) {
        if (failure == null) failure = exception;
        else failure.addSuppressed(exception);
      }
    }
    if (failure != null) throw failure;
  }

  private static void deleteDirectoryQuietly(Path directory) {
    if (directory == null) return;
    try {
      Files.deleteIfExists(directory);
    } catch (IOException ignored) {
      // Best-effort cleanup of empty staging directory.
    }
  }

  public static void restrictFilePermissions(Path path) throws IOException {
    if (!Files.exists(path)) return;
    if (Files.getFileStore(path).supportsFileAttributeView("posix")) {
      Files.setPosixFilePermissions(
          path, EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
      return;
    }
    PrivateFilePermissions.restrictFile(path);
  }
}
