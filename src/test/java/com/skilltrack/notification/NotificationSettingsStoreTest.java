package com.skilltrack.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NotificationSettingsStoreTest {
  @TempDir Path tempDirectory;

  @Test
  void loadsDefaultsOnFirstUseWithoutRequiringNotificationConfiguration() throws Exception {
    NotificationSettings settings =
        new NotificationSettingsStore(tempDirectory.resolve("new-settings")).load();

    assertThat(settings.emailEnabled()).isFalse();
    assertThat(settings.telegramEnabled()).isFalse();
    assertThat(settings.trayEnabled()).isFalse();
    assertThat(settings.journalEnabled()).isFalse();
    assertThat(settings.smtpHost()).isEmpty();
    assertThat(settings.smtpPassword()).isEmpty();
  }

  @Test
  void savesAndLoadsSettingsWithoutWritingCredentialsInPlainText() throws Exception {
    Path directory = tempDirectory.resolve("settings");
    NotificationSettingsStore store = new NotificationSettingsStore(directory);
    NotificationSettings settings =
        new NotificationSettings(
            true,
            "smtp.example.test",
            465,
            "smtp-login",
            "mail-secret",
            "skilltrack@example.test",
            "user@example.test",
            true,
            true,
            "telegram-secret",
            "12345",
            true,
            true,
            tempDirectory.resolve("notifications.log"));

    store.save(settings);
    NotificationSettings loaded = store.load();
    Path settingsFile = directory.resolve("notifications.properties");
    Path keyFile = settingsFile.resolveSibling("notifications.key");

    assertThat(loaded).isEqualTo(settings);
    String storedProperties = Files.readString(settingsFile);
    assertThat(storedProperties)
        .doesNotContain("smtp-login")
        .doesNotContain("mail-secret")
        .doesNotContain("telegram-secret");
    assertThat(settings.toString()).doesNotContain("mail-secret").doesNotContain("telegram-secret");
    if (Files.getFileStore(settingsFile).supportsFileAttributeView("posix")) {
      assertThat(Files.getPosixFilePermissions(settingsFile))
          .containsExactlyInAnyOrder(
              java.nio.file.attribute.PosixFilePermission.OWNER_READ,
              java.nio.file.attribute.PosixFilePermission.OWNER_WRITE);
      assertThat(Files.getPosixFilePermissions(settingsFile.getParent()))
          .containsExactlyInAnyOrder(
              java.nio.file.attribute.PosixFilePermission.OWNER_READ,
              java.nio.file.attribute.PosixFilePermission.OWNER_WRITE,
              java.nio.file.attribute.PosixFilePermission.OWNER_EXECUTE);
      assertThat(Files.getPosixFilePermissions(keyFile))
          .containsExactlyInAnyOrder(
              java.nio.file.attribute.PosixFilePermission.OWNER_READ,
              java.nio.file.attribute.PosixFilePermission.OWNER_WRITE);
    }
  }
}
