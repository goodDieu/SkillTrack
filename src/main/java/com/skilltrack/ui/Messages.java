package com.skilltrack.ui;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.prefs.Preferences;

public final class Messages {
  private static final String LANGUAGE_KEY = "language";
  private static volatile Preferences preferences =
      Preferences.userNodeForPackage(com.skilltrack.Main.class);

  static {
    // Service errors carry message keys; they read in the language chosen here.
    com.skilltrack.util.ValidationException.useLocale(Messages::locale);
  }

  private Messages() {}

  static void usePreferencesForTesting(Preferences testPreferences) {
    preferences = Objects.requireNonNull(testPreferences);
  }

  static void resetPreferences() {
    preferences = Preferences.userNodeForPackage(com.skilltrack.Main.class);
  }

  public static String get(String key) {
    return get(key, locale());
  }

  static String get(String key, Locale locale) {
    try {
      return ResourceBundle.getBundle("messages", locale).getString(key);
    } catch (MissingResourceException exception) {
      throw new IllegalArgumentException("Missing localized message: " + key, exception);
    }
  }

  public static String format(String key, Object... arguments) {
    return new MessageFormat(get(key), locale()).format(arguments);
  }

  static Locale locale() {
    String language = preferences.get(LANGUAGE_KEY, Locale.FRENCH.getLanguage());
    return switch (language) {
      case "en" -> Locale.ENGLISH;
      case "fr" -> Locale.FRENCH;
      default -> throw new IllegalStateException("Unsupported UI language: " + language);
    };
  }

  static void setLanguage(String language) {
    if (!"en".equals(language) && !"fr".equals(language)) {
      throw new IllegalArgumentException("Unsupported UI language: " + language);
    }
    preferences.put(LANGUAGE_KEY, language);
    SwingTexts.install();
  }

  static String navigationKey(String screen) {
    return switch (screen) {
      case "Dashboard" -> "nav.dashboard";
      case "Défis" -> "nav.challenges";
      case "Objectifs" -> "nav.objectives";
      case "Méthodes" -> "nav.methods";
      case "Carrière" -> "nav.career";
      case "Programmes" -> "nav.programmes";
      case "Studio" -> "nav.studio";
      case "Notifications" -> "nav.notifications";
      case "Paramètres" -> "nav.settings";
      default -> throw new IllegalArgumentException("Unknown screen: " + screen);
    };
  }
}
