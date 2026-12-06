package com.skilltrack.ui;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/** Application version, read from a resource filtered by Maven from the POM. */
public final class AppVersion {
  private static final String FALLBACK = "dev";
  private static final String VERSION = load();

  private AppVersion() {}

  public static String current() {
    return VERSION;
  }

  private static String load() {
    try (InputStream input =
        AppVersion.class.getResourceAsStream("/skilltrack-version.properties")) {
      if (input == null) return FALLBACK;
      Properties properties = new Properties();
      properties.load(input);
      String value = properties.getProperty("version", FALLBACK).trim();
      return value.isEmpty() || value.startsWith("${") ? FALLBACK : value;
    } catch (IOException exception) {
      return FALLBACK;
    }
  }
}
