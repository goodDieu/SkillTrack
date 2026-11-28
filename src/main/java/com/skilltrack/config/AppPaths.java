package com.skilltrack.config;

import java.nio.file.Files;
import java.nio.file.Path;

public final class AppPaths {
  private AppPaths() {}

  public static Path dataDirectory() {
    String os = System.getProperty("os.name").toLowerCase();
    if (os.contains("win")) {
      return Path.of(
          System.getenv().getOrDefault("APPDATA", System.getProperty("user.home")), "SkillTrack");
    }
    if (os.contains("mac")) {
      return Path.of(
          System.getProperty("user.home"), "Library", "Application Support", "SkillTrack");
    }
    return Path.of(System.getProperty("user.home"), ".local", "share", "SkillTrack");
  }

  public static Path databaseFile() {
    return dataDirectory().resolve("skilltrack.db");
  }

  public static void ensureDirectories() {
    try {
      Files.createDirectories(dataDirectory());
      Files.createDirectories(dataDirectory().resolve("backups"));
      Files.createDirectories(dataDirectory().resolve("logs"));
      if (!System.getProperty("os.name").toLowerCase().contains("win")) {
        dataDirectory().toFile().setReadable(false, false);
        dataDirectory().toFile().setWritable(false, false);
        dataDirectory().toFile().setExecutable(false, false);
        dataDirectory().toFile().setReadable(true, true);
        dataDirectory().toFile().setWritable(true, true);
        dataDirectory().toFile().setExecutable(true, true);
      }
    } catch (Exception exception) {
      throw new IllegalStateException("Cannot create SkillTrack data directories", exception);
    }
  }
}
