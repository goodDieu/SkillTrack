package com.skilltrack.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skilltrack.config.DatabaseEncryption;
import com.skilltrack.config.DatabaseManager;
import com.skilltrack.dao.AuthDaoJdbc;
import com.skilltrack.dao.DefiDaoJdbc;
import com.skilltrack.dao.ObjectifDaoJdbc;
import com.skilltrack.model.Defi;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.model.ObjectifType;
import com.skilltrack.notification.EmailChannel;
import com.skilltrack.service.AuthService;
import com.skilltrack.service.BackupService;
import com.skilltrack.util.SecretCipher;
import com.skilltrack.util.ValidationException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Base64;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Regression tests for the Track A (P0) security blockers. */
class TrackASecurityTest {
  private static final char[] PASSPHRASE = "a strong test phrase 2026".toCharArray();

  @TempDir Path tempDir;

  @Test
  void secretCipherBindsCiphertextToItsContextAndDetectsTampering() {
    SecretCipher cipher = new SecretCipher();
    String encrypted = cipher.encrypt("key", "mail-secret", "smtp.password");

    assertThat(encrypted).startsWith("v2:");
    assertThat(cipher.decrypt("key", encrypted, "smtp.password")).isEqualTo("mail-secret");
    assertThatThrownBy(() -> cipher.decrypt("key", encrypted, "telegram.token"))
        .isInstanceOf(IllegalStateException.class);

    byte[] raw = Base64.getDecoder().decode(encrypted.substring(3));
    raw[raw.length - 1] ^= 0x01;
    String tampered = "v2:" + Base64.getEncoder().encodeToString(raw);
    assertThatThrownBy(() -> cipher.decrypt("key", tampered, "smtp.password"))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void passphraseWithControlCharactersIsRejected() {
    assertThatThrownBy(
            () -> DatabaseEncryption.validatePassphrase("valid prefix\0 truncated".toCharArray()))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> DatabaseEncryption.validatePassphraseText("valid prefix\n and newline"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void closedManagerRefusesFurtherUseInsteadOfServingAZombieKey() throws Exception {
    DatabaseManager manager =
        DatabaseManager.forEncryptedPath(tempDir.resolve("skilltrack.db"), PASSPHRASE);
    manager.initialize();
    manager.close();

    assertThatThrownBy(manager::openConnection).isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(manager::getConnection).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void backupLeavesNoStagingArtifactsAndIsEncrypted() throws Exception {
    Path database = tempDir.resolve("skilltrack.db");
    Path backups = tempDir.resolve("backups");
    try (DatabaseManager manager = DatabaseManager.forEncryptedPath(database, PASSPHRASE)) {
      manager.initialize();
      Path backup = new BackupService(database, backups, new String(PASSPHRASE)).createBackup();

      assertThat(DatabaseEncryption.isPlaintextDatabase(backup)).isFalse();
      try (var entries = Files.list(backups)) {
        assertThat(entries.map(p -> p.getFileName().toString()))
            .allMatch(name -> name.endsWith(".db"));
      }
    }
  }

  @Test
  void timestampsAreFixedWidthSoTextComparisonMatchesChronologicalOrder() {
    LocalDateTime onTheMinute = LocalDateTime.of(2026, 11, 29, 14, 0, 0);
    LocalDateTime oneSecondLater = onTheMinute.plusSeconds(1);

    String a = AuthDaoJdbc.formatTimestamp(onTheMinute);
    String b = AuthDaoJdbc.formatTimestamp(oneSecondLater);

    assertThat(a).isEqualTo("2026-11-29T14:00:00.000");
    assertThat(a.compareTo(b)).isNegative();
    assertThat(AuthDaoJdbc.parseTimestamp("2026-11-29T14:00")).isEqualTo(onTheMinute);
  }

  @Test
  void lockedAccountCannotResumeOrRotateARememberedSession() throws Exception {
    try (DatabaseManager manager = DatabaseManager.forPath(tempDir.resolve("auth.db"))) {
      manager.initialize();
      AuthService service = new AuthService(manager.getConnection());
      service.register("Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());
      String token = service.createRememberedSession("ada@example.com");
      assertThat(service.hasValidRememberedSession(token)).isTrue();

      try (var statement = manager.getConnection().createStatement()) {
        statement.executeUpdate(
            "UPDATE utilisateur SET compte_verrouille_jusqua='"
                + AuthDaoJdbc.formatTimestamp(LocalDateTime.now().plusMinutes(30))
                + "'");
        manager.getConnection().commit();
      }

      assertThat(service.hasValidRememberedSession(token)).isFalse();
      assertThat(service.rotateRememberedSession(token)).isEmpty();
    }
  }

  @Test
  void validatingASessionDoesNotConsumeItUntilExplicitlyRotated() throws Exception {
    try (DatabaseManager manager = DatabaseManager.forPath(tempDir.resolve("auth2.db"))) {
      manager.initialize();
      AuthService service = new AuthService(manager.getConnection());
      service.register("Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());
      String token = service.createRememberedSession("ada@example.com");

      assertThat(service.hasValidRememberedSession(token)).isTrue();
      assertThat(service.hasValidRememberedSession(token)).isTrue();
      assertThat(service.rotateRememberedSession(token)).isPresent();
      assertThat(service.hasValidRememberedSession(token)).isFalse();
    }
  }

  @Test
  void unknownEmailFailsQuietlyAndMalformedEmailIsAValidationError() throws Exception {
    try (DatabaseManager manager = DatabaseManager.forPath(tempDir.resolve("auth3.db"))) {
      manager.initialize();
      AuthService service = new AuthService(manager.getConnection());
      service.register("Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());

      assertThat(service.authenticate("ghost@example.com", "WhateverPassword1!".toCharArray()))
          .isFalse();
      assertThatThrownBy(() -> service.authenticate("not-an-email", "x".toCharArray()))
          .isInstanceOf(ValidationException.class);
    }
  }

  @Test
  void challengesLinkedToAnObjectiveLoadWithoutClassCastException() throws Exception {
    try (DatabaseManager manager = DatabaseManager.forPath(tempDir.resolve("link.db"))) {
      manager.initialize();
      var connection = manager.getConnection();
      LocalDateTime now = LocalDateTime.now();
      Objectif objectif =
          new ObjectifDaoJdbc(connection)
              .create(
                  new Objectif(
                      0,
                      1,
                      "Objectif lié",
                      "",
                      ObjectifType.COURT_TERME,
                      LocalDate.now(),
                      now.plusDays(7),
                      ObjectifStatut.EN_COURS,
                      3,
                      null,
                      now,
                      now));
      DefiDaoJdbc dao = new DefiDaoJdbc(connection);
      dao.create(
          Defi.builder()
              .userId(1)
              .objectifId(objectif.id())
              .titre("Défi lié")
              .difficulte(2)
              .build());

      assertThat(dao.findAllForUser(1))
          .singleElement()
          .satisfies(d -> assertThat(d.objectifId()).contains(objectif.id()));
    }
  }

  @Test
  void duplicateWeeklyRecapRowsDoNotBreakTheV7UpgradePath() throws Exception {
    Path database = tempDir.resolve("legacy.db");
    String url = "jdbc:sqlite:" + database.toAbsolutePath();
    Flyway.configure()
        .dataSource(url, "", "")
        .locations("classpath:db/migration")
        .target("6")
        .load()
        .migrate();
    try (var connection = DriverManager.getConnection(url);
        var statement = connection.createStatement()) {
      for (int i = 0; i < 3; i++) {
        statement.executeUpdate(
            "INSERT INTO notification(user_id,type,message,date_creation,lu,ref_type,ref_id,canal)"
                + " VALUES(1,'RECAP_HEBDO','Récap','2026-11-01T10:00:00',0,'SEMAINE',202644,'FILE')");
      }
    }

    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      try (var statement = manager.getConnection().createStatement();
          var result =
              statement.executeQuery(
                  "SELECT COUNT(*) FROM notification WHERE type='RECAP_HEBDO'")) {
        assertThat(result.next()).isTrue();
        assertThat(result.getInt(1)).isEqualTo(1);
      }
    }
  }

  @Test
  void emailChannelRejectsCommaInjectedRecipientsBeforeAnyNetworkIo() {
    EmailChannel channel =
        new EmailChannel(
            "localhost",
            1,
            "",
            "",
            "sender@example.com",
            "victim@example.com,attacker@example.com",
            false);

    assertThatThrownBy(() -> channel.send("hello"))
        .isInstanceOf(jakarta.mail.internet.AddressException.class);
  }
}
