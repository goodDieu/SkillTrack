package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import javax.swing.JOptionPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DestructiveConfirmTest {
  private Preferences testNode;

  @BeforeEach
  void setUp() {
    testNode = Preferences.userRoot().node("skilltrack-test-" + UUID.randomUUID());
    Messages.usePreferencesForTesting(testNode);
  }

  @AfterEach
  void tearDown() throws BackingStoreException {
    try {
      if (testNode.nodeExists("")) testNode.removeNode();
    } finally {
      Messages.resetPreferences();
    }
  }

  @Test
  void cancelIsTheDefaultAndTheActionIsNamed() {
    Messages.setLanguage("fr");
    JOptionPane pane =
        UiComponents.destructiveConfirmPane("Supprimer ce jalon ?", "confirm.delete");

    assertThat(UiComponents.actionButtonOf(pane).getText()).isEqualTo("Supprimer");
    assertThat(UiComponents.actionButtonOf(pane).getClientProperty("FlatLaf.styleClass"))
        .isEqualTo("danger");
    assertThat(UiComponents.cancelButtonOf(pane).getText()).isEqualTo("Annuler");
    assertThat(pane.getInitialValue()).isSameAs(UiComponents.cancelButtonOf(pane));
    assertThat(pane.getMessageType()).isEqualTo(JOptionPane.WARNING_MESSAGE);
  }

  @Test
  void onlyTheActionButtonConfirms() {
    Messages.setLanguage("en");
    JOptionPane pane = UiComponents.destructiveConfirmPane("Delete?", "confirm.delete");
    assertThat(UiComponents.actionButtonOf(pane).getText()).isEqualTo("Delete");

    UiComponents.cancelButtonOf(pane).doClick();
    assertThat(pane.getValue()).isSameAs(UiComponents.cancelButtonOf(pane));

    UiComponents.actionButtonOf(pane).doClick();
    assertThat(pane.getValue()).isSameAs(UiComponents.actionButtonOf(pane));
  }

  @Test
  void everyDestructiveVerbIsTranslated() {
    for (String key :
        new String[] {
          "confirm.delete", "confirm.replace", "confirm.restore", "confirm.reset", "confirm.shorten"
        }) {
      assertThat(Messages.get(key, java.util.Locale.FRENCH))
          .isNotEqualTo(Messages.get(key, java.util.Locale.ENGLISH));
    }
  }
}
