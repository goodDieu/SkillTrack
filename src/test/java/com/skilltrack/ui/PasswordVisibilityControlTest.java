package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import javax.swing.JButton;
import javax.swing.JPasswordField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PasswordVisibilityControlTest {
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
  void togglesBetweenMaskedAndVisibleStates() {
    JPasswordField password = new JPasswordField();
    char maskedCharacter = password.getEchoChar();
    JButton visibility = PasswordVisibilityControl.attach(password);

    assertThat(maskedCharacter).isNotEqualTo((char) 0);
    assertThat(password.getEchoChar()).isEqualTo(maskedCharacter);

    visibility.doClick();

    assertThat(password.getEchoChar()).isEqualTo((char) 0);
    assertThat(visibility.getToolTipText()).isEqualTo("Masquer le mot de passe");

    visibility.doClick();

    assertThat(password.getEchoChar()).isEqualTo(maskedCharacter);
    assertThat(visibility.getToolTipText()).isEqualTo("Afficher le mot de passe");
  }

  @Test
  void togglesDatabasePassphraseVisibilityWithPassphraseLabels() {
    JPasswordField passphrase = new JPasswordField();
    JButton visibility =
        PasswordVisibilityControl.attach(passphrase, "database.key.show", "database.key.hide");

    assertThat(visibility.getToolTipText()).isEqualTo("Afficher la phrase secrète");

    visibility.doClick();

    assertThat(passphrase.getEchoChar()).isEqualTo((char) 0);
    assertThat(visibility.getToolTipText()).isEqualTo("Masquer la phrase secrète");
    assertThat(visibility.getAccessibleContext().getAccessibleName())
        .isEqualTo("Masquer la phrase secrète");
  }
}
