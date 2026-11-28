package com.skilltrack.notification;

import com.skilltrack.config.AppPaths;
import com.skilltrack.config.PrivateFilePermissions;
import com.skilltrack.util.SecretCipher;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Properties;

public final class NotificationSettingsStore {
  private static final String SETTINGS_FILE = "notifications.properties";
  private static final String KEY_FILE = "notifications.key";
  private final Path directory;
  private final SecretCipher cipher = new SecretCipher();

  public NotificationSettingsStore() {
    this(AppPaths.dataDirectory().resolve("settings"));
  }

  public NotificationSettingsStore(Path directory) {
    this.directory = directory;
  }

  public NotificationSettings load() throws IOException {
    Files.createDirectories(directory);
    setOwnerOnlyDirectory(directory);
    Properties properties = new Properties();
    Path settingsFile = directory.resolve(SETTINGS_FILE);
    if (Files.exists(settingsFile)) {
      setOwnerOnly(settingsFile);
      try (InputStream input = Files.newInputStream(settingsFile)) {
        properties.load(input);
      }
    }

    String smtpPassword = decrypt(properties.getProperty("smtp.password", ""));
    String telegramToken = decrypt(properties.getProperty("telegram.token", ""));
    return new NotificationSettings(
        bool(properties, "email.enabled"),
        properties.getProperty("smtp.host", ""),
        integer(properties, "smtp.port", 587),
        decrypt(properties.getProperty("smtp.username", "")),
        smtpPassword,
        properties.getProperty("email.sender", ""),
        properties.getProperty("email.recipient", ""),
        bool(properties, "smtp.ssl"),
        bool(properties, "telegram.enabled"),
        telegramToken,
        properties.getProperty("telegram.chatId", ""),
        bool(properties, "tray.enabled"),
        bool(properties, "journal.enabled"),
        Path.of(
            properties.getProperty(
                "journal.path",
                AppPaths.dataDirectory().resolve("logs/notifications.log").toString())));
  }

  public void save(NotificationSettings settings) throws IOException {
    Files.createDirectories(directory);
    setOwnerOnlyDirectory(directory);
    Properties properties = new Properties();
    properties.setProperty("email.enabled", Boolean.toString(settings.emailEnabled()));
    properties.setProperty("smtp.host", settings.smtpHost().trim());
    properties.setProperty("smtp.port", Integer.toString(settings.smtpPort()));
    properties.setProperty("smtp.username", encrypt(settings.smtpUsername().trim()));
    properties.setProperty("smtp.password", encrypt(settings.smtpPassword()));
    properties.setProperty("email.sender", settings.emailSender().trim());
    properties.setProperty("email.recipient", settings.emailRecipient().trim());
    properties.setProperty("smtp.ssl", Boolean.toString(settings.smtpSsl()));
    properties.setProperty("telegram.enabled", Boolean.toString(settings.telegramEnabled()));
    properties.setProperty("telegram.token", encrypt(settings.telegramToken()));
    properties.setProperty("telegram.chatId", settings.telegramChatId().trim());
    properties.setProperty("tray.enabled", Boolean.toString(settings.trayEnabled()));
    properties.setProperty("journal.enabled", Boolean.toString(settings.journalEnabled()));
    properties.setProperty("journal.path", settings.journalPath().toString());

    Path settingsFile = directory.resolve(SETTINGS_FILE);
    Path temporary = Files.createTempFile(directory, "notifications-", ".tmp");
    try {
      try (OutputStream output = Files.newOutputStream(temporary)) {
        properties.store(output, "SkillTrack notification settings");
      }
      setOwnerOnly(temporary);
      try {
        Files.move(
            temporary,
            settingsFile,
            java.nio.file.StandardCopyOption.ATOMIC_MOVE,
            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
        Files.move(temporary, settingsFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      }
      setOwnerOnly(settingsFile);
    } finally {
      Files.deleteIfExists(temporary);
    }
  }

  private String encrypt(String value) throws IOException {
    if (value == null || value.isEmpty()) return "";
    return cipher.encrypt(loadOrCreateKey(), value);
  }

  private String decrypt(String value) throws IOException {
    if (value.isEmpty()) return "";
    Path keyFile = directory.resolve(KEY_FILE);
    if (!Files.isRegularFile(keyFile)) {
      throw new IOException("Notification encryption key is missing.");
    }
    return cipher.decrypt(Files.readString(keyFile).trim(), value);
  }

  private String loadOrCreateKey() throws IOException {
    Files.createDirectories(directory);
    setOwnerOnlyDirectory(directory);
    Path keyFile = directory.resolve(KEY_FILE);
    if (Files.exists(keyFile)) {
      setOwnerOnly(keyFile);
      return Files.readString(keyFile).trim();
    }

    byte[] bytes = new byte[32];
    new SecureRandom().nextBytes(bytes);
    String key = Base64.getEncoder().encodeToString(bytes);
    try {
      Files.createFile(keyFile);
      setOwnerOnly(keyFile);
    } catch (java.nio.file.FileAlreadyExistsException exception) {
      return Files.readString(keyFile).trim();
    }
    Files.writeString(keyFile, key);
    setOwnerOnly(keyFile);
    return key;
  }

  private void setOwnerOnly(Path path) throws IOException {
    PrivateFilePermissions.restrictFile(path);
  }

  private void setOwnerOnlyDirectory(Path path) throws IOException {
    PrivateFilePermissions.restrictDirectory(path);
  }

  private boolean bool(Properties properties, String key) {
    return Boolean.parseBoolean(properties.getProperty(key, "false"));
  }

  private int integer(Properties properties, String key, int fallback) throws IOException {
    try {
      return Integer.parseInt(properties.getProperty(key, Integer.toString(fallback)));
    } catch (NumberFormatException exception) {
      throw new IOException("Invalid notification setting: " + key, exception);
    }
  }
}
