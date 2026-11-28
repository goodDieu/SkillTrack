package com.skilltrack.config;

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
      throw new IllegalArgumentException("La phrase secrète doit contenir au moins 14 caractères.");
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
    Path absoluteDatabase = database.toAbsolutePath().normalize();
    Path parent = absoluteDatabase.getParent();
    Path staged = Files.createTempFile(parent, "skilltrack-encrypted-", ".db");
    Path snapshot = Files.createTempFile(parent, "skilltrack-migration-", ".db");
    try {
      restrictFilePermissions(staged);
      restrictFilePermissions(snapshot);
      Files.delete(staged);
      Files.delete(snapshot);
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
    }
  }

  public static void encryptLegacyBackup(Path backup, String passphrase) throws Exception {
    Path absoluteBackup = backup.toAbsolutePath().normalize();
    Path staged = Files.createTempFile(absoluteBackup.getParent(), "skilltrack-backup-", ".db");
    try {
      restrictFilePermissions(staged);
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
    }
  }

  public static void validateEncryptedDatabase(Path database, String passphrase)
      throws SQLException {
    try (Connection connection = openEncrypted(database, passphrase);
        Statement statement = connection.createStatement()) {
      try (var result = statement.executeQuery("PRAGMA integrity_check")) {
        if (!result.next() || !"ok".equalsIgnoreCase(result.getString(1))) {
          throw new SQLException("La base SQLite chiffrée est endommagée.");
        }
      }
      try (var tables =
          connection.getMetaData().getTables(null, null, "utilisateur", new String[] {"TABLE"})) {
        if (!tables.next()) throw new SQLException("La base ne contient pas le profil SkillTrack.");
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
      for (Path artifact :
          new Path[] {
            database,
            Path.of(database + "-wal"),
            Path.of(database + "-shm"),
            Path.of(database + "-journal")
          }) {
        try {
          Files.deleteIfExists(artifact);
        } catch (IOException exception) {
          if (failure == null) failure = exception;
          else failure.addSuppressed(exception);
        }
      }
    }
    if (failure != null) throw failure;
  }

  public static void restrictFilePermissions(Path path) throws IOException {
    if (System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT).contains("win")) return;
    try {
      Files.setPosixFilePermissions(
          path, EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
    } catch (UnsupportedOperationException exception) {
      if (!path.toFile().setReadable(false, false)
          || !path.toFile().setWritable(false, false)
          || !path.toFile().setReadable(true, true)
          || !path.toFile().setWritable(true, true)) {
        throw new IOException("Cannot restrict database file permissions", exception);
      }
    }
  }
}
