package com.skilltrack.notification;

import com.skilltrack.config.AppPaths;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;

public final class FileJournalChannel implements NotificationChannel {
  private final Path file;

  public FileJournalChannel() {
    this(AppPaths.dataDirectory().resolve("logs/notifications.log"));
  }

  public FileJournalChannel(Path file) {
    this.file = file.toAbsolutePath().normalize();
  }

  public String name() {
    return "JOURNAL";
  }

  public boolean send(String message) throws Exception {
    Path parent = file.getParent();
    if (parent != null) Files.createDirectories(parent);
    String safeMessage = message.replace("\r", "\\r").replace("\n", "\\n");
    Files.writeString(
        file,
        LocalDateTime.now() + " " + safeMessage + "\n",
        StandardCharsets.UTF_8,
        StandardOpenOption.CREATE,
        StandardOpenOption.APPEND);
    return true;
  }
}
