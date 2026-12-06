package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Component;
import java.awt.Container;
import java.awt.EventQueue;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import javax.swing.JCheckBox;
import javax.swing.JScrollPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NotificationSettingsPanelTest {
  @TempDir Path tempDirectory;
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
  void presentsEveryExternalNotificationChannel() throws Exception {
    AtomicReference<NotificationSettingsPanel> panel = new AtomicReference<>();
    EventQueue.invokeAndWait(() ->
        panel.set(
            new NotificationSettingsPanel(
                new com.skilltrack.notification.NotificationSettingsStore(
                    tempDirectory.resolve("settings")))));

    List<String> options = new ArrayList<>();
    collectCheckBoxes(panel.get(), options);

    assertThat(options)
        .contains(
            "Activer l’e-mail",
            "Activer Telegram",
            "Activer les notifications système",
            "Enregistrer dans un fichier");
    assertThat(countScrollPanes(panel.get())).isZero();
  }

  @Test
  void emailTelegramAndJournalFieldsStartAtTheSameX() throws Exception {
    for (String language : List.of("fr", "en")) {
      Messages.setLanguage(language);
      AtomicReference<java.util.Set<Integer>> starts = new AtomicReference<>();
      EventQueue.invokeAndWait(() -> {
        NotificationSettingsPanel panel =
            new NotificationSettingsPanel(
                new com.skilltrack.notification.NotificationSettingsStore(
                    tempDirectory.resolve("settings-" + language)));
        panel.setSize(900, 1400);
        layoutTree(panel);
        java.util.Set<Integer> xs = new java.util.TreeSet<>();
        collectFieldStarts(panel, panel, xs);
        starts.set(xs);
      });
      assertThat(starts.get()).as(language).hasSize(1);
    }
  }

  private void layoutTree(Component component) {
    component.doLayout();
    if (component instanceof Container container) {
      for (Component child : container.getComponents()) layoutTree(child);
    }
  }

  private void collectFieldStarts(Component root, Component component, java.util.Set<Integer> xs) {
    if (component instanceof javax.swing.JLabel label && label.getLabelFor() != null) {
      xs.add(javax.swing.SwingUtilities.convertPoint(label.getLabelFor(), 0, 0, root).x);
    }
    if (component instanceof Container container) {
      for (Component child : container.getComponents()) collectFieldStarts(root, child, xs);
    }
  }

  private int countScrollPanes(Component component) {
    int count = component instanceof JScrollPane ? 1 : 0;
    if (component instanceof Container container) {
      for (Component child : container.getComponents()) count += countScrollPanes(child);
    }
    return count;
  }

  private void collectCheckBoxes(Component component, List<String> labels) {
    if (component instanceof JCheckBox checkBox) labels.add(checkBox.getText());
    if (component instanceof Container container) {
      for (Component child : container.getComponents()) collectCheckBoxes(child, labels);
    }
  }
}
