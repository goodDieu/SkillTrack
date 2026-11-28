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
}
