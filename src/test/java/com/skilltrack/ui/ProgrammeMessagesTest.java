package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

class ProgrammeMessagesTest {
  private static Set<String> keys(Locale locale) {
    ResourceBundle bundle = ResourceBundle.getBundle("messages", locale);
    Set<String> keys = new TreeSet<>();
    for (String key : Collections.list(bundle.getKeys())) keys.add(key);
    return keys;
  }

  @Test
  void englishAndFrenchBundlesHaveIdenticalKeys() {
    Set<String> en = keys(Locale.ENGLISH);
    Set<String> fr = keys(Locale.FRENCH);
    Set<String> onlyEn = new TreeSet<>(en);
    onlyEn.removeAll(fr);
    Set<String> onlyFr = new TreeSet<>(fr);
    onlyFr.removeAll(en);
    assertThat(onlyEn).as("keys only in EN").isEmpty();
    assertThat(onlyFr).as("keys only in FR").isEmpty();
  }

  @Test
  void programmeScreenIsRegisteredInNavigation() {
    assertThat(Messages.navigationKey("Programmes")).isEqualTo("nav.programmes");
    assertThat(Messages.get("nav.programmes", Locale.FRENCH)).isEqualTo("Programmes");
    assertThat(Messages.get("programme.create.title", Locale.ENGLISH))
        .isEqualTo("Build my programme");
    assertThat(Messages.get("programme.create.plan", Locale.FRENCH))
        .isEqualTo("Une étape par jour (une ligne par jour)");
  }
}
