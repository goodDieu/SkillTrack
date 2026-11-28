package com.skilltrack.notification;

import java.nio.file.Path;

public record NotificationSettings(
    boolean emailEnabled,
    String smtpHost,
    int smtpPort,
    String smtpUsername,
    String smtpPassword,
    String emailSender,
    String emailRecipient,
    boolean smtpSsl,
    boolean telegramEnabled,
    String telegramToken,
    String telegramChatId,
    boolean trayEnabled,
    boolean journalEnabled,
    Path journalPath) {

  public static NotificationSettings defaults() {
    return new NotificationSettings(
        false,
        "",
        587,
        "",
        "",
        "",
        "",
        false,
        false,
        "",
        "",
        false,
        false,
        com.skilltrack.config.AppPaths.dataDirectory().resolve("logs/notifications.log"));
  }

  @Override
  public String toString() {
    return "NotificationSettings[emailEnabled="
        + emailEnabled
        + ", smtpHost="
        + smtpHost
        + ", smtpPort="
        + smtpPort
        + ", emailConfigured="
        + !smtpUsername.isBlank()
        + ", telegramEnabled="
        + telegramEnabled
        + ", telegramConfigured="
        + !telegramToken.isBlank()
        + ", trayEnabled="
        + trayEnabled
        + ", journalEnabled="
        + journalEnabled
        + ", journalPath="
        + journalPath
        + "]";
  }
}
