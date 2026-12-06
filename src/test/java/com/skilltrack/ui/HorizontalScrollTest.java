package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.config.DatabaseManager;
import com.skilltrack.controller.AppController;
import com.skilltrack.dao.UtilisateurDaoJdbc;
import com.skilltrack.model.TemplateStyle;
import com.skilltrack.service.UtilisateurService;
import java.awt.Component;
import java.awt.Container;
import java.awt.EventQueue;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Lays every screen out at the width it gets in the smallest and in the default main window, with a
 * long error shown in each of its inline messages, and checks that no scroll pane shows a
 * horizontal scroll bar.
 */
class HorizontalScrollTest {
  /**
   * Content width of the main window at 1024 px and at its default 1280 px, sidebar expanded then
   * collapsed, and at the smallest window (860 px), where the sidebar is collapsed on its own.
   */
  private static final int[] CONTENT_WIDTHS = {
    contentWidth(1024, false),
    contentWidth(1280, false),
    contentWidth(1024, true),
    contentWidth(1280, true),
    contentWidth(Sidebar.MIN_WINDOW_WIDTH, true)
  };

  /** Window width minus the sidebar and the side margins of the page area. */
  private static int contentWidth(int windowWidth, boolean collapsed) {
    return windowWidth
        - (collapsed ? Sidebar.COLLAPSED_WIDTH : Sidebar.EXPANDED_WIDTH)
        - 2 * DesignTokens.SPACE_XL;
  }

  private static final String LONG_ERROR =
      "La durée doit être un nombre entier de jours compris entre 1 et 365 ; corrigez la valeur"
          + " saisie puis recommencez, le programme n'a pas été créé et rien n'a été enregistré.";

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
  void noScreenShowsAHorizontalScrollBarWithALongError() throws Exception {
    database = DatabaseManager.forPath(tempDirectory.resolve("skilltrack.db"));
    database.initialize();
    AppController controller = new AppController(database::openConnection);
    UtilisateurService users =
        new UtilisateurService(new UtilisateurDaoJdbc(database::openConnection));
    long userId = users.save("Awa", "awa@example.org", "Développeuse").id();
    // A programme makes the Programmes screen show its detail rows (list, actions, timer, note).
    controller
        .programmeService()
        .startCustom(
            userId,
            "Lessive hebdomadaire avec un titre assez long",
            2,
            List.of("Laver", "Repasser"),
            java.time.LocalDate.now());

    for (TemplateStyle style :
        new TemplateStyle[] {TemplateStyle.PAPER_CUTOUT, TemplateStyle.MOTION_3D}) {
      Map<String, JPanel> screens = new LinkedHashMap<>();
      EventQueue.invokeAndWait(() -> {
        AppThemePalette.applyToFlatLaf(style);
        screens.put("Défis", new ChallengesPanel(controller, users));
        screens.put("Objectifs", new ObjectivesPanel(controller, users));
        screens.put("Méthodes", new MethodsPanel(controller, users));
        screens.put("Carrière", new CareerPanel(controller, users, () -> {}));
        screens.put("Programmes", new ProgrammesPanel(controller, users));
        screens.put("Apparence", new StudioPanel(controller, users));
        screens.put("Notifications", new NotificationsPanel(controller, users, false));
        screens.put("Paramètres", new SettingsPanel(ignored -> {}, database, ignored -> {}));
        screens.put("Tableau de bord", new DashboardPanel(controller, users));
        // Screens load their data when shown, as the main window does on navigation.
        for (JPanel panel : screens.values()) refreshIfPossible(panel);
      });
      drainEventQueue();

      for (int width : CONTENT_WIDTHS) {
        List<String> defects = new ArrayList<>();
        EventQueue.invokeAndWait(() -> {
          for (Map.Entry<String, JPanel> screen : screens.entrySet()) {
            JPanel panel = screen.getValue();
            for (InlineMessage message : messagesOf(panel)) message.error(LONG_ERROR);
            layOut(panel, width, 560);
            layOut(panel, width, 560);
            for (JScrollPane scroll : scrollPanesOf(panel)) {
              if (scroll.isShowing() || scroll.getWidth() > 0) {
                if (scroll.getHorizontalScrollBar().isVisible()) {
                  defects.add(style + " " + width + " px: " + screen.getKey() + " scroll bar");
                }
                if (scroll.getViewport().getView() instanceof JComponent view
                    && !(view instanceof javax.swing.JTable)
                    && !(view instanceof javax.swing.text.JTextComponent)
                    && !(view instanceof javax.swing.JList)) {
                  for (String clipped : clippedControls(view)) {
                    defects.add(style + " " + width + " px: " + screen.getKey() + " " + clipped);
                  }
                }
              }
            }
          }
        });
        assertThat(defects).isEmpty();
      }
    }
  }

  /** Buttons, fields and combo boxes that go past the right edge of the scrolled view. */
  private static List<String> clippedControls(JComponent view) {
    List<String> clipped = new ArrayList<>();
    List<JComponent> controls = new ArrayList<>();
    collect(view, javax.swing.AbstractButton.class, new ArrayList<>()).forEach(controls::add);
    collect(view, javax.swing.text.JTextComponent.class, new ArrayList<>()).forEach(controls::add);
    collect(view, javax.swing.JComboBox.class, new ArrayList<>()).forEach(controls::add);
    for (JComponent control : controls) {
      if (!isVisibleIn(control, view) || control.getWidth() == 0) continue;
      String where = outside(control, view);
      if (where != null) {
        clipped.add(
            control.getClass().getSimpleName()
                + " '"
                + control.getAccessibleContext().getAccessibleName()
                + "' "
                + where);
      }
    }
    return clipped;
  }

  /**
   * Describes how the control goes past the edge of one of its containers (cut on the right, or
   * drawn below a row that asked for a single line), or null when it is fully inside.
   */
  private static String outside(JComponent control, JComponent view) {
    for (Container parent = control.getParent(); parent != null; parent = parent.getParent()) {
      java.awt.Rectangle bounds =
          javax.swing.SwingUtilities.convertRectangle(
              control.getParent(), control.getBounds(), parent);
      if (bounds.x + bounds.width > parent.getWidth() + 1
          || bounds.y + bounds.height > parent.getHeight() + 1) {
        return "outside "
            + parent.getClass().getSimpleName()
            + " "
            + bounds
            + " in "
            + parent.getSize();
      }
      if (parent == view) break;
    }
    return null;
  }

  private static boolean isVisibleIn(Component component, Component root) {
    for (Component c = component; c != null && c != root; c = c.getParent()) {
      if (!c.isVisible()) return false;
      if (c instanceof javax.swing.JViewport) return false;
    }
    return true;
  }

  private static void refreshIfPossible(JPanel panel) {
    try {
      panel.getClass().getMethod("refresh").invoke(panel);
    } catch (NoSuchMethodException ignored) {
      // screen without explicit reload
    } catch (ReflectiveOperationException exception) {
      throw new IllegalStateException(exception);
    }
  }

  private static void layOut(Container root, int width, int height) {
    root.setSize(width, height);
    root.invalidate();
    root.validate();
    layOutTree(root);
  }

  private static void layOutTree(Component component) {
    if (component instanceof Container container) {
      container.doLayout();
      for (Component child : container.getComponents()) layOutTree(child);
    }
  }

  private static List<InlineMessage> messagesOf(Component root) {
    List<InlineMessage> found = new ArrayList<>();
    collect(root, InlineMessage.class, found);
    return found;
  }

  private static List<JScrollPane> scrollPanesOf(Component root) {
    List<JScrollPane> found = new ArrayList<>();
    collect(root, JScrollPane.class, found);
    return found;
  }

  private static <T> List<T> collect(Component component, Class<T> type, List<T> found) {
    if (type.isInstance(component)) found.add(type.cast(component));
    if (component instanceof Container container) {
      for (Component child : container.getComponents()) collect(child, type, found);
    }
    return found;
  }

  private static void drainEventQueue() throws Exception {
    for (int i = 0; i < 20; i++) {
      Thread.sleep(25);
      EventQueue.invokeAndWait(() -> {});
    }
  }
}
