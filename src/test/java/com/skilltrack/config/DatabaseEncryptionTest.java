package com.skilltrack.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skilltrack.dao.DefiDaoJdbc;
import com.skilltrack.model.Defi;
import com.skilltrack.service.BackupService;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabaseEncryptionTest {
  private static final char[] PASSPHRASE = "a strong test phrase 2026".toCharArray();
  private static final char[] PORTABLE_BACKUP_PASSPHRASE =
      "portable backup phrase 2026".toCharArray();
  private static final char[] NEW_DEVICE_PASSPHRASE = "new device phrase 2026".toCharArray();
  private static final String WRONG_PASSPHRASE = "another strong test phrase";

  @TempDir Path tempDirectory;

  @Test
  void migratesExistingSqliteDatabaseToEncryptedStorageWithoutLosingData() throws Exception {
    Path database = tempDirectory.resolve("skilltrack.db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      new DefiDaoJdbc(manager.getConnection())
          .create(
              Defi.builder()
                  .userId(1)
                  .titre("Donnée avant chiffrement")
                  .description("")
                  .categorie("Migration")
                  .difficulte(2)
                  .build());
    }

    try (DatabaseManager manager = DatabaseManager.forEncryptedPath(database, PASSPHRASE)) {
      manager.initialize();
      assertThat(new DefiDaoJdbc(manager.getConnection()).findAllForUser(1))
          .extracting(Defi::titre)
          .containsExactly("Donnée avant chiffrement");
    }

    assertThat(DatabaseEncryption.isPlaintextDatabase(database)).isFalse();
    byte[] raw = Files.readAllBytes(database);
    assertThat(startsWith(raw, "SQLite format 3\0".getBytes(StandardCharsets.US_ASCII))).isFalse();
    assertThat(containsBytes(raw, "Donnée avant chiffrement".getBytes(StandardCharsets.UTF_8)))
        .isFalse();
    assertThat(containsBytes(raw, "Migration".getBytes(StandardCharsets.UTF_8))).isFalse();
    assertThatThrownBy(() -> DatabaseEncryption.openEncrypted(database, WRONG_PASSPHRASE))
        .isInstanceOf(java.sql.SQLException.class);
  }

  @Test
  void createsEncryptedBackupsThatRequireTheDatabasePassphrase() throws Exception {
    Path database = tempDirectory.resolve("skilltrack.db");
    Path backupDirectory = tempDirectory.resolve("backups");
    try (DatabaseManager manager = DatabaseManager.forEncryptedPath(database, PASSPHRASE)) {
      manager.initialize();
      new DefiDaoJdbc(manager.getConnection())
          .create(
              Defi.builder()
                  .userId(1)
                  .titre("Donnée de sauvegarde")
                  .description("")
                  .categorie("Sauvegarde")
                  .difficulte(1)
                  .build());
      Path backup =
          new BackupService(database, backupDirectory, new String(PASSPHRASE)).createBackup();

      assertThat(DatabaseEncryption.isPlaintextDatabase(database)).isFalse();
      assertThat(containsText(database, "Donnée de sauvegarde")).isFalse();
      assertThat(containsText(Path.of(database + "-wal"), "Donnée de sauvegarde")).isFalse();
      assertThatThrownBy(() -> DatabaseEncryption.openEncrypted(database, WRONG_PASSPHRASE))
          .isInstanceOf(java.sql.SQLException.class);
      BackupService.validateBackup(backup, new String(PASSPHRASE));
      assertThat(DatabaseEncryption.isPlaintextDatabase(backup)).isFalse();
      assertThat(containsText(backup, "Donnée de sauvegarde")).isFalse();
      assertThatThrownBy(() -> BackupService.validateBackup(backup, WRONG_PASSPHRASE))
          .isInstanceOf(IllegalArgumentException.class);
      assertThatThrownBy(() -> BackupService.validateBackup(backup))
          .isInstanceOf(IllegalArgumentException.class);
    }
  }

  @Test
  void migratesExistingPlaintextBackups() throws Exception {
    Path appDirectory = Files.createDirectory(tempDirectory.resolve("app"));
    Path database = appDirectory.resolve("skilltrack.db");
    Path backupDirectory = Files.createDirectory(appDirectory.resolve("backups"));
    Path legacyBackup = backupDirectory.resolve("skilltrack-old.db");
    try (var connection = DriverManager.getConnection("jdbc:sqlite:" + legacyBackup);
        var statement = connection.createStatement()) {
      statement.execute("CREATE TABLE utilisateur(id INTEGER PRIMARY KEY, nom TEXT)");
      statement.execute("INSERT INTO utilisateur VALUES(1, 'Local')");
    }

    try (DatabaseManager manager = DatabaseManager.forEncryptedPath(database, PASSPHRASE)) {
      manager.initialize();
    }

    assertThat(DatabaseEncryption.isPlaintextDatabase(legacyBackup)).isFalse();
    BackupService.validateBackup(legacyBackup, new String(PASSPHRASE));
  }

  @Test
  void restoresEncryptedBackupWithoutCreatingPlaintextDatabaseFiles() throws Exception {
    Path source = tempDirectory.resolve("source.db");
    Path target = tempDirectory.resolve("target.db");
    Path backupDirectory = tempDirectory.resolve("backups");
    Path backup;
    try (DatabaseManager manager = DatabaseManager.forEncryptedPath(source, PASSPHRASE)) {
      manager.initialize();
      new DefiDaoJdbc(manager.getConnection())
          .create(
              Defi.builder()
                  .userId(1)
                  .titre("Donnée restaurée")
                  .description("")
                  .categorie("Restauration")
                  .difficulte(1)
                  .build());
      backup = new BackupService(source, backupDirectory, new String(PASSPHRASE)).createBackup();
    }

    try (DatabaseManager manager = DatabaseManager.forEncryptedPath(target, PASSPHRASE)) {
      manager.initialize();
      manager.scheduleRestore(backup);
    }
    try (DatabaseManager manager = DatabaseManager.forEncryptedPath(target, PASSPHRASE)) {
      manager.initialize();
      assertThat(new DefiDaoJdbc(manager.getConnection()).findAllForUser(1))
          .extracting(Defi::titre)
          .containsExactly("Donnée restaurée");
    }
    assertThat(DatabaseEncryption.isPlaintextDatabase(target)).isFalse();
  }

  @Test
  void encryptsLegacyPendingRestoreBeforeApplyingIt() throws Exception {
    Path database = tempDirectory.resolve("skilltrack.db");
    Path legacyBackup = tempDirectory.resolve("legacy-backup.db");
    try (DatabaseManager manager = DatabaseManager.forPath(legacyBackup)) {
      manager.initialize();
      new DefiDaoJdbc(manager.getConnection())
          .create(
              Defi.builder()
                  .userId(1)
                  .titre("Restauration historique")
                  .description("")
                  .categorie("Migration")
                  .difficulte(1)
                  .build());
    }
    Path pending = database.resolveSibling(database.getFileName() + ".restore-pending");
    Files.copy(legacyBackup, pending);

    try (DatabaseManager manager = DatabaseManager.forEncryptedPath(database, PASSPHRASE)) {
      manager.initialize();
      assertThat(new DefiDaoJdbc(manager.getConnection()).findAllForUser(1))
          .extracting(Defi::titre)
          .containsExactly("Restauration historique");
    }

    assertThat(Files.exists(pending)).isFalse();
    assertThat(DatabaseEncryption.isPlaintextDatabase(database)).isFalse();
  }

  @Test
  void restoresEncryptedBackupImmediatelyUsingTheDatabaseKey() throws Exception {
    Path source = tempDirectory.resolve("immediate-source.db");
    Path target = tempDirectory.resolve("immediate-target.db");
    try (DatabaseManager manager = DatabaseManager.forEncryptedPath(source, PASSPHRASE)) {
      manager.initialize();
      new DefiDaoJdbc(manager.getConnection())
          .create(
              Defi.builder()
                  .userId(1)
                  .titre("Restauration immédiate")
                  .description("")
                  .categorie("Restauration")
                  .difficulte(1)
                  .build());
    }
    Path backupFile =
        new BackupService(
                source, tempDirectory.resolve("immediate-backups"), new String(PASSPHRASE))
            .createBackup();
    try (DatabaseManager manager = DatabaseManager.forEncryptedPath(target, PASSPHRASE)) {
      manager.initialize();
      manager.restoreFrom(backupFile);
      assertThat(new DefiDaoJdbc(manager.getConnection()).findAllForUser(1))
          .extracting(Defi::titre)
          .containsExactly("Restauration immédiate");
    }
    assertThat(DatabaseEncryption.isPlaintextDatabase(target)).isFalse();
  }

  @Test
  void restoresPortableBackupEncryptedWithDifferentPassphrase() throws Exception {
    Path source = tempDirectory.resolve("portable-source.db");
    Path target = tempDirectory.resolve("portable-target.db");
    Path backup;
    try (DatabaseManager manager =
        DatabaseManager.forEncryptedPath(source, PORTABLE_BACKUP_PASSPHRASE)) {
      manager.initialize();
      new DefiDaoJdbc(manager.getConnection())
          .create(
              Defi.builder()
                  .userId(1)
                  .titre("Donnée transférée")
                  .description("")
                  .categorie("Transfert")
                  .difficulte(2)
                  .build());
      backup =
          new BackupService(
                  source,
                  tempDirectory.resolve("portable-backups"),
                  new String(PORTABLE_BACKUP_PASSPHRASE))
              .createBackup();
    }

    try (DatabaseManager manager =
        DatabaseManager.forEncryptedPath(target, NEW_DEVICE_PASSPHRASE)) {
      manager.initialize();
      new DefiDaoJdbc(manager.getConnection())
          .create(
              Defi.builder()
                  .userId(1)
                  .titre("Donnée locale à sauvegarder")
                  .description("")
                  .categorie("Transfert")
                  .difficulte(1)
                  .build());

      Path safetyBackup = manager.createBackup();
      assertThatThrownBy(() ->
              manager.restoreFromEncryptedBackup(
                  backup, "wrong portable backup passphrase 2026".toCharArray()))
          .isInstanceOf(IllegalStateException.class);
      assertThat(new DefiDaoJdbc(manager.getConnection()).findAllForUser(1))
          .extracting(Defi::titre)
          .containsExactly("Donnée locale à sauvegarder");

      manager.restoreFromEncryptedBackup(backup, PORTABLE_BACKUP_PASSPHRASE);

      assertThat(Files.exists(safetyBackup)).isTrue();
      assertThat(new DefiDaoJdbc(manager.getConnection()).findAllForUser(1))
          .extracting(Defi::titre)
          .containsExactly("Donnée transférée");
    }

    assertThat(DatabaseEncryption.isPlaintextDatabase(target)).isFalse();
    assertThatThrownBy(
            () -> DatabaseEncryption.openEncrypted(target, new String(PORTABLE_BACKUP_PASSPHRASE)))
        .isInstanceOf(java.sql.SQLException.class);
    try (DatabaseManager manager =
        DatabaseManager.forEncryptedPath(target, NEW_DEVICE_PASSPHRASE)) {
      manager.initialize();
      assertThat(new DefiDaoJdbc(manager.getConnection()).findAllForUser(1))
          .extracting(Defi::titre)
          .containsExactly("Donnée transférée");
    }
  }

  private static boolean startsWith(byte[] data, byte[] prefix) {
    if (data.length < prefix.length) return false;
    for (int i = 0; i < prefix.length; i++) if (data[i] != prefix[i]) return false;
    return true;
  }

  private static boolean containsBytes(byte[] data, byte[] needle) {
    outer:
    for (int i = 0; i <= data.length - needle.length; i++) {
      for (int j = 0; j < needle.length; j++) if (data[i + j] != needle[j]) continue outer;
      return true;
    }
    return false;
  }

  private boolean containsText(Path path, String value) throws Exception {
    if (!Files.isRegularFile(path)) return false;
    return containsBytes(Files.readAllBytes(path), value.getBytes(StandardCharsets.UTF_8));
  }
}
