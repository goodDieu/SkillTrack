package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.event.KeyEvent;
import java.util.Locale;
import java.util.UUID;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import javax.swing.UIManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SwingTextsTest {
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
      SwingTexts.install();
    }
  }

  @Test
  void fileChooserFollowsTheChosenLanguage() {
    Messages.setLanguage("fr");
    assertThat(UIManager.getString("FileChooser.lookInLabelText")).isEqualTo("Rechercher dans :");
    assertThat(UIManager.getString("FileChooser.fileNameLabelText")).isEqualTo("Nom du fichier :");
    assertThat(UIManager.getString("OptionPane.cancelButtonText")).isEqualTo("Annuler");

    Messages.setLanguage("en");
    assertThat(UIManager.getString("FileChooser.lookInLabelText")).isEqualTo("Look in:");
    assertThat(UIManager.getString("FileChooser.fileNameLabelText")).isEqualTo("File name:");
    assertThat(UIManager.getString("OptionPane.cancelButtonText")).isEqualTo("Cancel");
  }

  @Test
  void everyFileChooserKeyIsTranslatedInBothLanguages() {
    for (String key : SwingTexts.FILE_CHOOSER_KEYS) {
      String french = Messages.get("filechooser." + key, Locale.FRENCH);
      String english = Messages.get("filechooser." + key, Locale.ENGLISH);
      assertThat(french).as(key).isNotBlank();
      assertThat(english).as(key).isNotBlank();
    }
    assertThat(Messages.get("filechooser.lookInLabelText", Locale.FRENCH))
        .isNotEqualTo(Messages.get("filechooser.lookInLabelText", Locale.ENGLISH));
  }

  @Test
  void mnemonicIsTheFirstLetterOfTheTranslatedLabel() {
    Messages.setLanguage("fr");
    assertThat(UIManager.get("FileChooser.lookInLabelMnemonic")).isEqualTo(KeyEvent.VK_R);
    Messages.setLanguage("en");
    assertThat(UIManager.get("FileChooser.lookInLabelMnemonic")).isEqualTo(KeyEvent.VK_L);
    assertThat(SwingTexts.mnemonicOf("Économie")).isEqualTo(KeyEvent.VK_C);
  }
}
