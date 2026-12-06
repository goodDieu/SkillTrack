package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Locale;
import java.util.UUID;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MessagesTest {
  private Preferences testNode;

  @BeforeEach
  void setUp() {
    testNode = Preferences.userRoot().node("skilltrack-test-" + UUID.randomUUID());
    Messages.usePreferencesForTesting(testNode);
  }

  @AfterEach
  void tearDown() throws BackingStoreException {
    try {
      if (testNode != null && testNode.nodeExists("")) {
        testNode.removeNode();
      }
    } finally {
      Messages.resetPreferences();
    }
  }

  @Test
  void resolvesNavigationAndDashboardMessagesInFrenchAndEnglish() {
    assertThat(Messages.get("nav.challenges", Locale.FRENCH)).isEqualTo("Défis");
    assertThat(Messages.get("nav.challenges", Locale.ENGLISH)).isEqualTo("Challenges");
    assertThat(Messages.get("dashboard.week.empty", Locale.FRENCH))
        .isEqualTo("Les progrès de la semaine apparaîtront ici");
    assertThat(Messages.get("dashboard.week.empty", Locale.ENGLISH))
        .isEqualTo("Your progress for the week will appear here");
    assertThat(Messages.navigationKey("Objectifs")).isEqualTo("nav.objectives");
    assertThatThrownBy(() -> Messages.navigationKey("Unknown"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void rejectsUnsupportedLanguageCodes() {
    assertThatThrownBy(() -> Messages.setLanguage("de"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Unsupported UI language");
  }

  @Test
  void languagePreferenceIsVisibleToMessageLookupsImmediately() {
    String previousLanguage = Messages.locale().getLanguage();
    try {
      Messages.setLanguage("en");
      assertThat(Messages.get("nav.challenges")).isEqualTo("Challenges");
      Messages.setLanguage("fr");
      assertThat(Messages.get("nav.challenges")).isEqualTo("Défis");
    } finally {
      Messages.setLanguage(previousLanguage);
    }
  }

  @Test
  void allHardcodedMessageKeysInSourceExistInBothLanguages() throws Exception {
    java.nio.file.Path srcDir = java.nio.file.Path.of("src", "main", "java");
    if (!java.nio.file.Files.isDirectory(srcDir)) return;
    java.util.regex.Pattern pattern =
        java.util.regex.Pattern.compile("Messages\\.(?:get|format)\\(\\s*\"([a-zA-Z0-9._-]+)\"");
    try (var stream = java.nio.file.Files.walk(srcDir)) {
      stream
          .filter(p -> p.toString().endsWith(".java"))
          .forEach(path -> {
            try {
              String content = java.nio.file.Files.readString(path);
              var matcher = pattern.matcher(content);
              while (matcher.find()) {
                String key = matcher.group(1);
                if (key.endsWith(".")) continue;
                assertThat(Messages.get(key, Locale.ENGLISH))
                    .as("Key %s in %s (EN)", key, path)
                    .isNotBlank();
                assertThat(Messages.get(key, Locale.FRENCH))
                    .as("Key %s in %s (FR)", key, path)
                    .isNotBlank();
              }
            } catch (Exception e) {
              throw new RuntimeException(e);
            }
          });
    }
  }

  @Test
  void notificationChannelsAreShownWithAReadableName() {
    Messages.setLanguage("fr");
    assertThat(NotificationsPanel.channelLabel("IN_APP")).isEqualTo("Dans l’application");
    assertThat(NotificationsPanel.channelLabel("JOURNAL")).isEqualTo("Fichier");
    Messages.setLanguage("en");
    assertThat(NotificationsPanel.channelLabel("IN_APP")).isEqualTo("In the app");
    assertThat(NotificationsPanel.channelLabel("TRAY")).isEqualTo("System");
    assertThat(NotificationsPanel.channelLabel("OTHER")).isEqualTo("OTHER");
  }

  @Test
  void refusedImagesAreExplainedInTheInterfaceLanguage() {
    Messages.setLanguage("fr");
    assertThat(
            StudioPanel.imageErrorReason(
                new com.skilltrack.util.ValidationException("validation.image.format")))
        .isEqualTo("le fichier n’est pas une image PNG, JPG ou GIF lisible.");
    Messages.setLanguage("en");
    assertThat(
            StudioPanel.imageErrorReason(
                new com.skilltrack.util.ValidationException("validation.image.size.max")))
        .isEqualTo("the image is larger than allowed (10 MB).");
  }

  @Test
  void serviceErrorsFollowTheInterfaceLanguage() {
    Messages.setLanguage("fr");
    com.skilltrack.util.ValidationException error =
        new com.skilltrack.util.ValidationException("validation.name.required");
    assertThat(error.getMessage()).isEqualTo("Le nom est obligatoire");
    Messages.setLanguage("en");
    assertThat(error.getMessage()).isEqualTo("The name is required");
  }
}
