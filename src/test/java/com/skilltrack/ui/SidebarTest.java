package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.model.TemplateStyle;
import java.awt.EventQueue;
import java.awt.Rectangle;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SidebarTest {
  private static final String[] SCREENS = {
    "Dashboard",
    "Défis",
    "Objectifs",
    "Méthodes",
    "Carrière",
    "Programmes",
    "Studio",
    "Notifications",
    "Paramètres"
  };

  private Preferences testNode;
  private final AtomicInteger widenRequests = new AtomicInteger();

  @BeforeEach
  void setUp() {
    testNode = Preferences.userRoot().node("skilltrack-test-" + UUID.randomUUID());
    Messages.usePreferencesForTesting(testNode);
    AppThemePalette.usePreferencesForTesting(testNode);
  }

  @AfterEach
  void tearDown() throws Exception {
    EventQueue.invokeAndWait(() -> AppThemePalette.applyToFlatLaf(TemplateStyle.PAPER_CUTOUT));
    try {
      if (testNode.nodeExists("")) testNode.removeNode();
    } catch (BackingStoreException ignored) {
      // best effort
    } finally {
      Messages.resetPreferences();
      AppThemePalette.resetPreferences();
    }
  }

  private Sidebar sidebar(boolean narrow) throws Exception {
    AtomicReference<Sidebar> built = new AtomicReference<>();
    EventQueue.invokeAndWait(() -> {
      Sidebar sidebar =
          new Sidebar(SCREENS, screen -> {}, () -> {}, widenRequests::incrementAndGet, narrow);
      sidebar.setAnimationEnabled(false);
      sidebar.select("Défis");
      built.set(sidebar);
    });
    return built.get();
  }

  private static void layOut(Sidebar sidebar) {
    sidebar.setSize(sidebar.getPreferredSize().width, 760);
    layOutTree(sidebar);
  }

  private static void layOutTree(java.awt.Component component) {
    component.doLayout();
    if (component instanceof java.awt.Container container) {
      for (java.awt.Component child : container.getComponents()) layOutTree(child);
    }
  }

  /** Centre x of a navigation icon, in sidebar coordinates. */
  private static int iconCentre(Sidebar sidebar, Sidebar.NavigationButton button) {
    Rectangle bounds =
        SwingUtilities.convertRectangle(button.getParent(), button.getBounds(), sidebar);
    return bounds.x + button.getInsets().left + DesignTokens.ICON_SIZE / 2;
  }

  @Test
  void startsExpandedWithLabels() throws Exception {
    Sidebar sidebar = sidebar(false);
    EventQueue.invokeAndWait(() -> {
      layOut(sidebar);
      assertThat(sidebar.isCollapsed()).isFalse();
      assertThat(sidebar.getWidth()).isEqualTo(DesignTokens.SIDEBAR_WIDTH);
      assertThat(sidebar.items()).allSatisfy(item -> assertThat(item.getText()).isNotBlank());
      assertThat(sidebar.toggleButton().getAccessibleContext().getAccessibleName())
          .isEqualTo("Réduire le menu");
      assertThat(sidebar.toggleButton().getToolTipText()).isEqualTo("Réduire le menu (Ctrl+B)");
    });
  }

  @Test
  void collapsesToCentredIconsAndExpandsBack() throws Exception {
    Sidebar sidebar = sidebar(false);
    EventQueue.invokeAndWait(() -> {
      layOut(sidebar);
      int expandedIconCentre = iconCentre(sidebar, sidebar.items().get(0));

      sidebar.toggle();
      layOut(sidebar);
      assertThat(sidebar.isCollapsed()).isTrue();
      assertThat(sidebar.getWidth()).isEqualTo(Sidebar.COLLAPSED_WIDTH);
      for (Sidebar.NavigationButton item : sidebar.items()) {
        assertThat(item.getText()).isNullOrEmpty();
        assertThat(item.getToolTipText()).isEqualTo(item.label());
        assertThat(item.getAccessibleContext().getAccessibleName()).contains(item.label());
        // Centred, and at the same x as when expanded: nothing jumps.
        assertThat(iconCentre(sidebar, item)).isEqualTo(sidebar.getWidth() / 2);
        assertThat(iconCentre(sidebar, item)).isEqualTo(expandedIconCentre);
      }
      assertThat(sidebar.items().get(1).isSelected()).isTrue();
      assertThat(sidebar.themeButton().getText()).isNullOrEmpty();
      assertThat(sidebar.themeButton().getToolTipText()).isNotBlank();
      assertThat(sidebar.toggleButton().getAccessibleContext().getAccessibleName())
          .isEqualTo("Agrandir le menu");

      sidebar.toggle();
      layOut(sidebar);
      assertThat(sidebar.isCollapsed()).isFalse();
      assertThat(sidebar.getWidth()).isEqualTo(DesignTokens.SIDEBAR_WIDTH);
      assertThat(sidebar.items().get(0).getText()).isEqualTo("Tableau de bord");
    });
  }

  @Test
  void remembersTheChoiceBetweenLaunches() throws Exception {
    Sidebar first = sidebar(false);
    EventQueue.invokeAndWait(first::toggle);
    assertThat(AppThemePalette.loadSidebarCollapsed()).isTrue();

    Sidebar next = sidebar(false);
    assertThat(next.isCollapsed()).isTrue();
    assertThat(next.currentWidth()).isEqualTo(Sidebar.COLLAPSED_WIDTH);

    EventQueue.invokeAndWait(next::toggle);
    assertThat(AppThemePalette.loadSidebarCollapsed()).isFalse();
    assertThat(sidebar(false).isCollapsed()).isFalse();
  }

  @Test
  void narrowWindowCollapsesWithoutOverridingTheUserChoice() throws Exception {
    Sidebar sidebar = sidebar(false);
    EventQueue.invokeAndWait(() -> {
      sidebar.setWindowWidth(880);
      assertThat(sidebar.isCollapsed()).isTrue();
      assertThat(sidebar.isCollapsedByUser()).isFalse();
      assertThat(AppThemePalette.loadSidebarCollapsed()).isFalse();

      sidebar.setWindowWidth(1280);
      assertThat(sidebar.isCollapsed()).isFalse();

      // Collapsed on purpose, it stays collapsed after the window was narrow then wide.
      sidebar.toggle();
      sidebar.setWindowWidth(880);
      sidebar.setWindowWidth(1280);
      assertThat(sidebar.isCollapsed()).isTrue();
    });
  }

  @Test
  void expandingInANarrowWindowAsksForAWiderWindow() throws Exception {
    Sidebar sidebar = sidebar(true);
    assertThat(sidebar.isCollapsed()).isTrue();
    EventQueue.invokeAndWait(sidebar::toggle);
    assertThat(widenRequests.get()).isEqualTo(1);
    // The window is now wide: the sidebar expands.
    EventQueue.invokeAndWait(() -> sidebar.setWindowWidth(1024));
    assertThat(sidebar.isCollapsed()).isFalse();
  }

  @Test
  void staysCollapsedAfterAHotThemeSwitchAndInEnglish() throws Exception {
    Messages.setLanguage("en");
    Sidebar sidebar = sidebar(false);
    EventQueue.invokeAndWait(() -> {
      sidebar.toggle();
      AppThemePalette.applyToFlatLaf(TemplateStyle.MOTION_3D);
      SwingUtilities.updateComponentTreeUI(sidebar);
      sidebar.refreshThemeColors(true);
      layOut(sidebar);
      assertThat(sidebar.getWidth()).isEqualTo(Sidebar.COLLAPSED_WIDTH);
      assertThat(sidebar.items()).allSatisfy(item -> assertThat(item.getText()).isNullOrEmpty());
      assertThat(sidebar.items().get(0).getToolTipText()).isEqualTo("Dashboard");
      assertThat(sidebar.toggleButton().getAccessibleContext().getAccessibleName())
          .isEqualTo("Expand the menu");
      assertThat(sidebar.getBackground()).isEqualTo(DesignTokens.sidebar());
    });
  }

  @Test
  void collapsedLeavesTheContentMoreRoomThanTheMinimumWindowNeeds() {
    // At the smallest window the collapsed sidebar leaves at least the room of 1024 px expanded.
    assertThat(Sidebar.MIN_WINDOW_WIDTH - Sidebar.COLLAPSED_WIDTH)
        .isGreaterThanOrEqualTo(1024 - Sidebar.EXPANDED_WIDTH);
    assertThat(Sidebar.MIN_WINDOW_WIDTH).isLessThan(Sidebar.AUTO_COLLAPSE_BELOW);
  }
}
