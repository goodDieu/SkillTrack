package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.config.DatabaseManager;
import com.skilltrack.controller.AppController;
import com.skilltrack.dao.UtilisateurDaoJdbc;
import com.skilltrack.model.TemplateStyle;
import com.skilltrack.service.UtilisateurService;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.EventQueue;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.plaf.basic.BasicArrowButton;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Builds the main screens in the light theme, switches to dark and back at runtime, and checks that
 * no input, button, combo box or label keeps a color of the previous theme.
 */
class ThemeSwitchTest {
  @TempDir Path tempDirectory;
  private Preferences testNode;
  private DatabaseManager database;

  @BeforeEach
  void setUp() {
    testNode = Preferences.userRoot().node("skilltrack-test-" + UUID.randomUUID());
    Messages.usePreferencesForTesting(testNode);
    AppThemePalette.usePreferencesForTesting(testNode);
  }

  @AfterEach
  void tearDown() throws Exception {
    EventQueue.invokeAndWait(() -> AppThemePalette.applyToFlatLaf(TemplateStyle.PAPER_CUTOUT));
    if (database != null) database.close();
    try {
      if (testNode != null && testNode.nodeExists("")) testNode.removeNode();
    } catch (BackingStoreException ignored) {
      // best effort
    } finally {
      Messages.resetPreferences();
      AppThemePalette.resetPreferences();
    }
  }

  @Test
  void everyScreenFollowsHotThemeSwitchesBothWays() throws Exception {
    database = DatabaseManager.forPath(tempDirectory.resolve("skilltrack.db"));
    database.initialize();
    AppController controller = new AppController(database::openConnection);
    UtilisateurService users =
        new UtilisateurService(new UtilisateurDaoJdbc(database::openConnection));
    users.save("Awa", "awa@example.org", "Développeuse");

    List<JPanel> root = new ArrayList<>();
    EventQueue.invokeAndWait(() -> {
      AppThemePalette.applyToFlatLaf(TemplateStyle.PAPER_CUTOUT);
      root.add(buildScreens(controller, users, database));
    });
    drainEventQueue();

    EventQueue.invokeAndWait(() -> assertThat(themeDefects(root.get(0), false)).isEmpty());

    EventQueue.invokeAndWait(() -> switchTo(root.get(0), TemplateStyle.MOTION_3D));
    drainEventQueue();
    EventQueue.invokeAndWait(() -> assertThat(themeDefects(root.get(0), true)).isEmpty());

    EventQueue.invokeAndWait(() -> switchTo(root.get(0), TemplateStyle.PAPER_CUTOUT));
    drainEventQueue();
    EventQueue.invokeAndWait(() -> assertThat(themeDefects(root.get(0), false)).isEmpty());

    EventQueue.invokeAndWait(() -> switchTo(root.get(0), TemplateStyle.MOTION_3D));
    drainEventQueue();
    EventQueue.invokeAndWait(() -> assertThat(themeDefects(root.get(0), true)).isEmpty());
  }

  @Test
  void settingsMarkTheButtonOfTheThemeInUse() throws Exception {
    database = DatabaseManager.forPath(tempDirectory.resolve("skilltrack.db"));
    database.initialize();
    EventQueue.invokeAndWait(() -> {
      AppThemePalette.applyToFlatLaf(TemplateStyle.PAPER_CUTOUT);
      SettingsPanel settings = new SettingsPanel(ignored -> {}, database, ignored -> {});
      javax.swing.JToggleButton light = toggle(settings, Messages.get("settings.light"));
      javax.swing.JToggleButton dark = toggle(settings, Messages.get("settings.dark"));
      assertThat(light.isSelected()).isTrue();
      assertThat(dark.isSelected()).isFalse();
      AppThemePalette.applyToFlatLaf(TemplateStyle.MOTION_3D);
      settings.refreshThemeColors();
      assertThat(dark.isSelected()).isTrue();
      assertThat(light.isSelected()).isFalse();
    });
  }

  @Test
  void appearanceSelectsTheThemeChangedElsewhere() throws Exception {
    database = DatabaseManager.forPath(tempDirectory.resolve("skilltrack.db"));
    database.initialize();
    AppController controller = new AppController(database::openConnection);
    UtilisateurService users =
        new UtilisateurService(new UtilisateurDaoJdbc(database::openConnection));
    users.save("Awa", "awa@example.org", "Développeuse");
    EventQueue.invokeAndWait(() -> {
      AppThemePalette.applyToFlatLaf(TemplateStyle.PAPER_CUTOUT);
      StudioPanel studio = new StudioPanel(controller, users);
      AppThemePalette.applyToFlatLaf(TemplateStyle.MOTION_3D);
      studio.refreshThemeColors();
      javax.swing.JToggleButton selected = selectedRadio(studio);
      assertThat(selected).isNotNull();
      assertThat(selected.getText()).isEqualTo(Messages.get("studio.style.3d"));
    });
  }

  private static javax.swing.JToggleButton selectedRadio(Container root) {
    for (Component child : root.getComponents()) {
      if (child instanceof JRadioButton radio && radio.isSelected()) return radio;
      if (child instanceof Container container) {
        javax.swing.JToggleButton found = selectedRadio(container);
        if (found != null) return found;
      }
    }
    return null;
  }

  private static javax.swing.JToggleButton toggle(Container root, String text) {
    for (Component child : root.getComponents()) {
      if (child instanceof javax.swing.JToggleButton button && text.equals(button.getText())) {
        return button;
      }
      if (child instanceof Container container) {
        javax.swing.JToggleButton found = toggle(container, text);
        if (found != null) return found;
      }
    }
    return null;
  }

  @Test
  void lookAndFeelColorsAreReplaceableResources() throws Exception {
    EventQueue.invokeAndWait(() -> {
      AppThemePalette.applyToFlatLaf(TemplateStyle.PAPER_CUTOUT);
      JTextField field = new JTextField();
      JLabel label = new JLabel("Nom");
      JPanel panel = new JPanel();
      panel.add(field);
      panel.add(label);
      AppThemePalette.applyToFlatLaf(TemplateStyle.MOTION_3D);
      ThemeColor.refreshTree(panel);
      AppThemePalette.Palette dark = AppThemePalette.forStyle(TemplateStyle.MOTION_3D);
      assertThat(field.getBackground()).isEqualTo(dark.input());
      assertThat(label.getForeground()).isEqualTo(dark.text());
    });
  }

  @Test
  void tokenColorsSetOnComponentsAreResolvedAgain() throws Exception {
    EventQueue.invokeAndWait(() -> {
      AppThemePalette.applyToFlatLaf(TemplateStyle.PAPER_CUTOUT);
      JLabel caption = new JLabel("Aide");
      caption.setForeground(DesignTokens.muted());
      JPanel card = new JPanel();
      card.setBackground(DesignTokens.surface());
      card.add(caption);
      AppThemePalette.applyToFlatLaf(TemplateStyle.MOTION_3D);
      ThemeColor.refreshTree(card);
      AppThemePalette.Palette dark = AppThemePalette.forStyle(TemplateStyle.MOTION_3D);
      assertThat(caption.getForeground()).isEqualTo(dark.muted());
      assertThat(card.getBackground()).isEqualTo(dark.surface());
    });
  }

  private static JPanel buildScreens(
      AppController controller, UtilisateurService users, DatabaseManager database) {
    JPanel cards = new JPanel(new CardLayout());
    cards.add(new DashboardPanel(controller, users), "Dashboard");
    cards.add(new ChallengesPanel(controller, users), "Défis");
    cards.add(new ObjectivesPanel(controller, users), "Objectifs");
    cards.add(new MethodsPanel(controller, users), "Méthodes");
    cards.add(new CareerPanel(controller, users, () -> {}), "Carrière");
    cards.add(new ProgrammesPanel(controller, users), "Programmes");
    cards.add(new StudioPanel(controller, users), "Studio");
    cards.add(new NotificationsPanel(controller, users, false), "Notifications");
    cards.add(new SettingsPanel(ignored -> {}, database, ignored -> {}), "Paramètres");
    // Generic controls, as the dialogs build them.
    JPanel form = new JPanel();
    JLabel help = new JLabel("Une étape par jour");
    help.setForeground(DesignTokens.muted());
    form.add(new JLabel("Nom"));
    form.add(new JTextField("Programme"));
    form.add(new JTextArea("Jour 1"));
    form.add(new JComboBox<>(new String[] {"Lecture"}));
    form.add(new JButton("Modifier le programme"));
    form.add(new JCheckBox("Rappel"));
    form.add(new JRadioButton("Sombre"));
    form.add(help);
    cards.add(form, "Formulaire");
    return cards;
  }

  private static void switchTo(Component root, TemplateStyle style) {
    AppThemePalette.applyToFlatLaf(style);
    // Same per-tree refresh as ThemeColor.refreshAllWindows(); the test runs without windows.
    ThemeColor.refreshTree(root);
  }

  private static void drainEventQueue() throws Exception {
    for (int i = 0; i < 20; i++) {
      Thread.sleep(25);
      EventQueue.invokeAndWait(() -> {});
    }
  }

  /** Controls and labels whose colors belong to the other theme, or whose text is unreadable. */
  static List<String> themeDefects(Component root, boolean dark) {
    List<String> defects = new ArrayList<>();
    collect(root, dark, defects);
    return defects;
  }

  private static void collect(Component component, boolean dark, List<String> defects) {
    String text = textOf(component);
    if (text != null && component.isEnabled() && !(component instanceof BasicArrowButton)) {
      Color background = backgroundOf(component);
      Color foreground = component.getForeground();
      double luminance = luminance(background);
      String where = component.getClass().getName() + " '" + text + "'";
      if (dark && luminance > 0.45) defects.add("light background in dark theme: " + where);
      if (!dark && luminance < 0.05) defects.add("dark background in light theme: " + where);
      boolean readable =
          text.isEmpty()
              || component instanceof JTable
              || component instanceof JList
              || DesignTokens.contrastRatio(foreground, background) >= 4.5;
      if (!readable) {
        defects.add(
            String.format(
                "unreadable text (%.2f): %s",
                DesignTokens.contrastRatio(foreground, background), where));
      }
    }
    if (component instanceof Container container) {
      for (Component child : container.getComponents()) collect(child, dark, defects);
    }
  }

  private static String textOf(Component component) {
    if (component instanceof JLabel label) return label.getText() == null ? "" : label.getText();
    if (component instanceof AbstractButton button) {
      return button.getText() == null ? "" : button.getText();
    }
    if (component instanceof JTextComponent || component instanceof JComboBox) return "";
    if (component instanceof JList || component instanceof JTable) return "";
    return null;
  }

  private static Color backgroundOf(Component component) {
    boolean paintsOwnBackground =
        component instanceof JTextComponent
            || component instanceof JComboBox
            || component instanceof JList
            || component instanceof JTable
            || (component instanceof JButton button && button.isContentAreaFilled());
    if (paintsOwnBackground) return component.getBackground();
    for (Component c = component.getParent(); c != null; c = c.getParent()) {
      if (c.isOpaque() && c.getBackground() != null) return c.getBackground();
    }
    return component instanceof JComponent ? component.getBackground() : Color.GRAY;
  }

  private static double luminance(Color color) {
    double[] rgb = {color.getRed() / 255.0, color.getGreen() / 255.0, color.getBlue() / 255.0};
    for (int i = 0; i < rgb.length; i++) {
      rgb[i] = rgb[i] <= 0.04045 ? rgb[i] / 12.92 : Math.pow((rgb[i] + 0.055) / 1.055, 2.4);
    }
    return 0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2];
  }
}
