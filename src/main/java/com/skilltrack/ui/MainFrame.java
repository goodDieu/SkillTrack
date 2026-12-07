package com.skilltrack.ui;

import com.skilltrack.config.DatabaseManager;
import com.skilltrack.controller.AppController;
import com.skilltrack.dao.UtilisateurDaoJdbc;
import com.skilltrack.model.TemplateAsset;
import com.skilltrack.model.TemplateImageSlot;
import com.skilltrack.model.TemplateStyle;
import com.skilltrack.model.Utilisateur;
import com.skilltrack.notification.DueNotificationGenerator;
import com.skilltrack.notification.NotificationScheduler;
import com.skilltrack.service.AuthService;
import com.skilltrack.service.RememberedSessionStore;
import com.skilltrack.service.UtilisateurService;
import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.Locale;
import java.util.Map;
import javax.swing.*;
import javax.swing.Icon;
import javax.swing.border.EmptyBorder;

public final class MainFrame extends JFrame {
  private final CardLayout cards = new CardLayout();
  private final JPanel content = new JPanel(cards);
  private final AppController controller;
  private final UtilisateurService utilisateurService;
  private final AuthService authService;
  private TemplateStyle currentStyle = AppThemePalette.loadSavedStyle();
  private BufferedImage accountAvatar;
  private String profileName;
  private Sidebar sidebar;
  private JPanel workspace;
  private JPanel pageArea;
  private JPanel topbar;
  private JPanel appFooter;
  private JButton accountButton;
  private DashboardPanel dashboardPanel;
  private ChallengesPanel challengesPanel;
  private CareerPanel careerPanel;
  private MethodsPanel methodsPanel;
  private StudioPanel studioPanel;
  private ObjectivesPanel objectivesPanel;
  private ProgrammesPanel programmesPanel;
  private SettingsPanel settingsPanel;
  private NotificationsPanel notificationsPanel;
  private String currentScreen = "Dashboard";

  /**
   * Interval of the background cycle: creation of the notifications that became due, then count of
   * the unread ones.
   */
  static final int UNREAD_REFRESH_MS = 60_000;

  private final NotificationScheduler notificationScheduler;
  private int unreadNotifications;

  /**
   * Incremented whenever the counter receives a fresher value; a background result computed before
   * is ignored. Read off the Swing thread by the notification cycle.
   */
  private final java.util.concurrent.atomic.AtomicLong unreadGeneration =
      new java.util.concurrent.atomic.AtomicLong();

  public MainFrame() {
    super(Messages.get("app.name"));
    setIconImages(AppLogo.createWindowIcons());
    AppThemePalette.applyToFlatLaf(currentStyle);
    // Below 900 px the sidebar collapses on its own, so the content keeps its 1024 px width.
    setMinimumSize(new Dimension(Sidebar.MIN_WINDOW_WIDTH, 700));
    setSize(1280, 800);
    setLocationByPlatform(true);
    setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
    try {
      controller = new AppController(DatabaseManager.getInstance()::openConnection);
      utilisateurService =
          new UtilisateurService(
              new UtilisateurDaoJdbc(DatabaseManager.getInstance()::openConnection));
      authService = new AuthService(DatabaseManager.getInstance()::openConnection);
    } catch (Exception exception) {
      throw new IllegalStateException("Cannot initialize controller", exception);
    }
    content.setOpaque(false);
    rebuildLocalizedUi(true);
    refreshAccountAvatar();
    getRootPane()
        .registerKeyboardAction(
            event -> applyAppStyle(AppThemePalette.toggleLightDark(currentStyle)),
            javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_D, InputEvent.CTRL_DOWN_MASK),
            JComponent.WHEN_IN_FOCUSED_WINDOW);
    getRootPane()
        .registerKeyboardAction(
            event -> sidebar.toggle(),
            javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_B, InputEvent.CTRL_DOWN_MASK),
            JComponent.WHEN_IN_FOCUSED_WINDOW);
    addComponentListener(
        new java.awt.event.ComponentAdapter() {
          @Override
          public void componentResized(java.awt.event.ComponentEvent event) {
            if (sidebar != null) sidebar.setWindowWidth(getWidth());
          }
        });
    notificationScheduler =
        new NotificationScheduler(
            new DueNotificationGenerator(controller.notificationService()),
            controller.notificationService(),
            this::activeUserIdIfOpen,
            new NotificationScheduler.Listener() {
              @Override
              public long cycleStarting() {
                return unreadGeneration.get();
              }

              @Override
              public void cycleCompleted(NotificationScheduler.CycleResult result, long token) {
                SwingUtilities.invokeLater(() -> applyCycleResult(result, token));
              }
            },
            java.time.Duration.ofMillis(UNREAD_REFRESH_MS));
    notificationScheduler.start();
    addWindowListener(
        new java.awt.event.WindowAdapter() {
          // Closing the window exits the application, whose shutdown closes the database: the
          // cycle ends first.
          @Override
          public void windowClosing(java.awt.event.WindowEvent event) {
            notificationScheduler.close();
          }

          @Override
          public void windowClosed(java.awt.event.WindowEvent event) {
            notificationScheduler.close();
          }
        });
    getRootPane()
        .registerKeyboardAction(
            event -> navigateTo("Défis"),
            javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_F, InputEvent.CTRL_DOWN_MASK),
            JComponent.WHEN_IN_FOCUSED_WINDOW);
  }

  private Color currentAccent() {
    return AppThemePalette.forStyle(currentStyle).accent();
  }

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

  private Sidebar buildSidebar() {
    Sidebar built =
        new Sidebar(
            SCREENS,
            this::navigateTo,
            () -> applyAppStyle(AppThemePalette.toggleLightDark(currentStyle)),
            this::widenForExpandedSidebar,
            getWidth() > 0 && getWidth() < Sidebar.AUTO_COLLAPSE_BELOW);
    built.select(currentScreen);
    built.setUnreadNotifications(unreadNotifications);
    return built;
  }

  /** Expanding the sidebar in a narrow window: give the content the room it had at 1024 px. */
  private void widenForExpandedSidebar() {
    if ((getExtendedState() & Frame.MAXIMIZED_HORIZ) != 0) return;
    int wanted = Math.max(getWidth(), 1024);
    java.awt.Rectangle screen = getGraphicsConfiguration().getBounds();
    setSize(Math.min(wanted, screen.width), getHeight());
  }

  private JPanel buildTopbar() {
    topbar = new JPanel(new BorderLayout(DesignTokens.SPACE_M, 0));
    topbar.setBackground(DesignTokens.surface());
    topbar.setBorder(topbarBorder());
    JLabel localStatus = UiComponents.caption(Messages.get("topbar.local"));
    localStatus.setIcon(
        new AppIcon(AppIcon.Name.KEY, DesignTokens.muted(), DesignTokens.ICON_SIZE));
    localStatus.setIconTextGap(DesignTokens.SPACE_S);

    JPanel accountArea = UiComponents.flowRight(DesignTokens.SPACE_S);
    accountButton = buildAccountButton();
    accountArea.add(accountButton);
    topbar.add(localStatus, BorderLayout.WEST);
    topbar.add(accountArea, BorderLayout.EAST);
    return topbar;
  }

  private static javax.swing.border.Border topbarBorder() {
    return BorderFactory.createCompoundBorder(
        AppThemePalette.matte(0, 0, 1, 0, DesignTokens.border()),
        BorderFactory.createEmptyBorder(
            DesignTokens.SPACE_S,
            DesignTokens.SPACE_XL,
            DesignTokens.SPACE_S,
            DesignTokens.SPACE_XL));
  }

  private static javax.swing.border.Border footerBorder() {
    return BorderFactory.createCompoundBorder(
        AppThemePalette.matte(1, 0, 0, 0, DesignTokens.border()),
        BorderFactory.createEmptyBorder(
            DesignTokens.SPACE_S,
            DesignTokens.SPACE_XL,
            DesignTokens.SPACE_S,
            DesignTokens.SPACE_XL));
  }

  private JButton buildAccountButton() {
    String name = currentProfileName();
    JButton button =
        new JButton(name) {
          @Override
          public Icon getIcon() {
            return AvatarHelper.createCircularIcon(
                accountAvatar, initials(currentProfileName()), currentAccent(), 28);
          }
        };
    UiComponents.quiet(button);
    button.setIconTextGap(DesignTokens.SPACE_S);
    button.setHorizontalTextPosition(SwingConstants.LEFT);
    button.setToolTipText(Messages.get("account.menu.tooltip"));
    button.getAccessibleContext().setAccessibleName(Messages.format("account.menu.name", name));
    button.addActionListener(event -> {
      JPopupMenu menu = new JPopupMenu();
      menu.add(menuHeading(currentProfileName()));
      menu.addSeparator();
      menu.add(
          menuItem(
              AppIcon.Name.PROFILE,
              Messages.get("account.menu.profile"),
              Messages.get("account.menu.profile.tooltip"),
              this::openProfile));
      menu.add(
          menuItem(
              AppIcon.Name.GOAL,
              Messages.get("account.menu.objectives"),
              Messages.get("account.menu.objectives.tooltip"),
              () -> navigateTo("Objectifs")));
      menu.add(
          menuItem(
              AppIcon.Name.CAREER,
              Messages.get("account.menu.career"),
              Messages.get("account.menu.career.tooltip"),
              () -> navigateTo("Carrière")));
      menu.addSeparator();
      menu.add(
          menuItem(
              AppIcon.Name.KEY,
              Messages.get("account.menu.security"),
              Messages.get("account.menu.security.tooltip"),
              this::openSecurity));
      menu.addSeparator();
      menu.add(
          menuItem(
              AppIcon.Name.LOGOUT,
              Messages.get("account.menu.logout"),
              Messages.get("account.menu.logout.tooltip"),
              this::logout));
      menu.show(button, button.getWidth() - menu.getPreferredSize().width, button.getHeight());
    });
    return button;
  }

  private JPanel buildAppFooter() {
    JPanel footer = new JPanel(new BorderLayout());
    footer.setBackground(DesignTokens.surface());
    footer.setBorder(footerBorder());
    footer.add(UiComponents.caption(Messages.get("footer.privacy")), BorderLayout.WEST);
    footer.add(
        UiComponents.caption(Messages.format("footer.author", AppVersion.current())),
        BorderLayout.EAST);
    return footer;
  }

  private void applyAppStyle(TemplateStyle style) {
    currentStyle = style == null ? TemplateStyle.PAPER_CUTOUT : style;
    AppThemePalette.saveStylePreference(currentStyle);
    AppThemePalette.applyLive(currentStyle);
    applyChromeColors();
  }

  private void setTheme(boolean dark) {
    TemplateStyle target =
        dark
            ? TemplateStyle.MOTION_3D
            : (AppThemePalette.forStyle(currentStyle).dark()
                ? AppThemePalette.toggleLightDark(currentStyle)
                : currentStyle);
    applyAppStyle(target);
  }

  private void refreshAccountAvatar() {
    new SwingWorker<BufferedImage, Void>() {
      @Override
      protected BufferedImage doInBackground() {
        return utilisateurService
            .findActive()
            .map(user -> {
              Map<TemplateImageSlot, TemplateAsset> assets =
                  controller.templateStudioService().loadAssets(user.id());
              TemplateAsset asset = assets.get(TemplateImageSlot.PROFILE_AVATAR);
              return asset == null ? null : AvatarHelper.decodeSquareAvatar(asset.imageData());
            })
            .orElse(null);
      }

      @Override
      protected void done() {
        try {
          accountAvatar = get();
        } catch (Exception ignored) {
          accountAvatar = null;
        }
        if (accountButton != null) {
          accountButton.repaint();
        }
        if (dashboardPanel != null) {
          dashboardPanel.setAvatarImage(accountAvatar);
        }
      }
    }.execute();
  }

  private void applyChromeColors() {
    Color surface = DesignTokens.surface();
    applyThemeColors(getContentPane(), surface);
    if (sidebar != null) {
      sidebar.refreshThemeColors(AppThemePalette.forStyle(currentStyle).dark());
      sidebar.select(currentScreen);
    }
    if (workspace != null) workspace.setBackground(DesignTokens.canvas());
    if (pageArea != null) pageArea.setBackground(DesignTokens.canvas());
    if (topbar != null) {
      topbar.setBackground(surface);
      topbar.setBorder(topbarBorder());
    }
    if (appFooter != null) {
      appFooter.setBackground(surface);
      appFooter.setBorder(footerBorder());
    }
    if (dashboardPanel != null) dashboardPanel.refreshThemeColors();
    if (challengesPanel != null) challengesPanel.refreshThemeColors();
    if (careerPanel != null) careerPanel.refreshThemeColors();
    if (programmesPanel != null) programmesPanel.refreshThemeColors();
    if (studioPanel != null) studioPanel.refreshThemeColors();
    if (settingsPanel != null) settingsPanel.refreshThemeColors();
    if (accountButton != null) accountButton.repaint();
    revalidate();
    repaint();
  }

  /**
   * Chrome that the look and feel does not cover: the rounded border of scroll panes and the colors
   * of JFreeChart charts, which are not Swing properties. Component colors themselves follow the
   * theme through UIResource defaults and {@link ThemeColor}.
   */
  private void applyThemeColors(Component component, Color surface) {
    if (component instanceof JScrollPane scrollPane
        && !(scrollPane.getBorder() instanceof EmptyBorder)) {
      if (UiComponents.isTextInputScrollPane(scrollPane)) {
        // An editable text area is an input: it keeps the field border of the look and feel
        // (focus ring, error outline) instead of the card border, whose rounded corners the
        // opaque text area would paint over.
        scrollPane.setBorder(UIManager.getBorder("ScrollPane.border"));
      } else {
        scrollPane.setBorder(AppThemePalette.scrollPaneBorder(currentStyle));
      }
    }
    if (component instanceof org.jfree.chart.ChartPanel chartPanel) {
      var chart = chartPanel.getChart();
      chart.setBackgroundPaint(surface);
      if (chart.getTitle() != null) {
        chart.getTitle().setPaint(UIManager.getColor("Label.foreground"));
      }
      var plot = chart.getPlot();
      plot.setBackgroundPaint(surface);
      if (plot instanceof org.jfree.chart.plot.CategoryPlot categoryPlot) {
        categoryPlot.setRangeGridlinePaint(AppThemePalette.forStyle(currentStyle).border());
        categoryPlot.getDomainAxis().setLabelPaint(UIManager.getColor("Label.foreground"));
        categoryPlot.getDomainAxis().setTickLabelPaint(UIManager.getColor("Label.foreground"));
        categoryPlot.getRangeAxis().setLabelPaint(UIManager.getColor("Label.foreground"));
        categoryPlot.getRangeAxis().setTickLabelPaint(UIManager.getColor("Label.foreground"));
      }
    }
    if (component instanceof Container container) {
      for (Component child : container.getComponents()) {
        applyThemeColors(child, surface);
      }
    }
  }

  private void rebuildLocalizedUi(boolean loadNotifications) {
    setTitle(Messages.get("app.name"));
    content.removeAll();
    dashboardPanel = createDashboardPanel();
    content.add(dashboardPanel, "Dashboard");
    challengesPanel = new ChallengesPanel(controller, utilisateurService);
    content.add(challengesPanel, "Défis");
    objectivesPanel = new ObjectivesPanel(controller, utilisateurService);
    content.add(objectivesPanel, "Objectifs");
    methodsPanel = new MethodsPanel(controller, utilisateurService);
    content.add(methodsPanel, "Méthodes");
    careerPanel = createCareerPanel();
    content.add(careerPanel, "Carrière");
    programmesPanel = new ProgrammesPanel(controller, utilisateurService);
    content.add(programmesPanel, "Programmes");
    studioPanel =
        new StudioPanel(
            controller, utilisateurService, this::applyAppStyle, this::refreshAccountAvatar);
    content.add(studioPanel, "Studio");
    notificationsPanel =
        new NotificationsPanel(
            controller, utilisateurService, loadNotifications, this::showUnreadNotifications);
    content.add(notificationsPanel, "Notifications");
    settingsPanel =
        new SettingsPanel(
            this::setTheme, DatabaseManager.getInstance(), ignored -> rebuildLocalizedUi(false));
    content.add(settingsPanel, "Paramètres");

    sidebar = buildSidebar();
    workspace = new JPanel(new BorderLayout(0, 0));
    workspace.add(buildTopbar(), BorderLayout.NORTH);
    pageArea = new JPanel(new BorderLayout());
    pageArea.setBorder(
        BorderFactory.createEmptyBorder(
            DesignTokens.SPACE_L,
            DesignTokens.SPACE_XL,
            DesignTokens.SPACE_L,
            DesignTokens.SPACE_XL));
    pageArea.add(content, BorderLayout.CENTER);
    workspace.add(pageArea, BorderLayout.CENTER);
    appFooter = buildAppFooter();
    workspace.add(appFooter, BorderLayout.SOUTH);

    getContentPane().removeAll();
    add(sidebar, BorderLayout.WEST);
    add(workspace, BorderLayout.CENTER);
    cards.show(content, currentScreen);
    if ("Notifications".equals(currentScreen)) notificationsPanel.loadIfNeeded();
    sidebar.select(currentScreen);
    applyChromeColors();
    revalidate();
    repaint();
  }

  private void navigateTo(String screen) {
    if ("Dashboard".equals(screen)) {
      dashboardPanel.refreshData();
    } else if ("Défis".equals(screen) && challengesPanel != null) {
      challengesPanel.refresh();
    } else if ("Carrière".equals(screen)) {
      content.remove(careerPanel);
      careerPanel = createCareerPanel();
      content.add(careerPanel, "Carrière");
    }

    cards.show(content, screen);
    currentScreen = screen;
    if ("Studio".equals(screen) && studioPanel != null) studioPanel.refreshData();
    if ("Programmes".equals(screen) && programmesPanel != null) programmesPanel.refresh();
    // Programmes create and edit objectives: the list must not show stale rows.
    if ("Objectifs".equals(screen) && objectivesPanel != null) objectivesPanel.refresh();
    // Challenges created since the last visit must be offered when attaching a method.
    if ("Méthodes".equals(screen) && methodsPanel != null) methodsPanel.refresh();
    if ("Notifications".equals(screen)) notificationsPanel.loadIfNeeded();
    sidebar.select(screen);
    content.revalidate();
    content.repaint();
  }

  /**
   * Profile of the background cycle, read on the scheduler thread; none once the database is
   * closed, so that a late cycle never reopens it.
   */
  private java.util.OptionalLong activeUserIdIfOpen() {
    if (DatabaseManager.isClosedOrAbsent()) return java.util.OptionalLong.empty();
    return utilisateurService
        .findActive()
        .map(user -> java.util.OptionalLong.of(user.id()))
        .orElseGet(java.util.OptionalLong::empty);
  }

  /** Result of a background cycle, on the Swing thread. */
  private void applyCycleResult(NotificationScheduler.CycleResult result, long token) {
    if (!notificationScheduler.isRunning()) return;
    // A newer count (from the Notifications screen) wins over one computed before it.
    if (token == unreadGeneration.get()) applyUnreadCount(result.unread());
    if (!result.created().isEmpty() && notificationsPanel != null) notificationsPanel.reloadList();
  }

  private void showUnreadNotifications(int count) {
    unreadGeneration.incrementAndGet();
    applyUnreadCount(count);
  }

  private void applyUnreadCount(int count) {
    unreadNotifications = count;
    if (sidebar != null) sidebar.setUnreadNotifications(count);
  }

  private DashboardPanel createDashboardPanel() {
    DashboardPanel panel = new DashboardPanel(controller, utilisateurService);
    if (accountAvatar != null) {
      panel.setAvatarImage(accountAvatar);
    }
    return panel;
  }

  private CareerPanel createCareerPanel() {
    return new CareerPanel(controller, utilisateurService, this::openProfile);
  }

  private void openProfile() {
    new ProfileDialog(this, utilisateurService).setVisible(true);
    reloadProfileName();
    String name = currentProfileName();
    accountButton.setText(name);
    accountButton
        .getAccessibleContext()
        .setAccessibleName(Messages.format("account.menu.name", name));
    accountButton.repaint();
    dashboardPanel.refreshProfileName();
  }

  /**
   * Name of the active profile, read once from the database and kept: the account button paints its
   * initials on every repaint and theme refresh, and each query opens the encrypted database (a key
   * derivation of several hundred milliseconds) on the Swing thread.
   */
  private String currentProfileName() {
    if (profileName == null) reloadProfileName();
    return profileName;
  }

  private void reloadProfileName() {
    profileName =
        utilisateurService.findActive().map(Utilisateur::nom).orElse(Messages.get("account.name"));
  }

  private String initials(String name) {
    String[] parts = name.trim().split("\\s+");
    if (parts.length == 0 || parts[0].isEmpty()) return "?";
    String first = parts[0].substring(0, 1);
    return parts.length == 1
        ? first.toUpperCase(Locale.ROOT)
        : (first + parts[parts.length - 1].substring(0, 1)).toUpperCase(Locale.ROOT);
  }

  private JLabel menuHeading(String name) {
    JLabel heading = new JLabel(name);
    heading.setFont(DesignTokens.bodyStrongFont());
    heading.setBorder(
        BorderFactory.createEmptyBorder(
            DesignTokens.SPACE_S,
            DesignTokens.SPACE_M,
            DesignTokens.SPACE_S,
            DesignTokens.SPACE_L));
    heading.getAccessibleContext().setAccessibleName(Messages.format("account.menu.active", name));
    return heading;
  }

  private JMenuItem menuItem(AppIcon.Name icon, String label, String tooltip, Runnable action) {
    JMenuItem item =
        new JMenuItem(label, new AppIcon(icon, DesignTokens.muted(), DesignTokens.ICON_SIZE));
    item.setIconTextGap(DesignTokens.SPACE_S);
    item.setToolTipText(tooltip);
    item.getAccessibleContext().setAccessibleName(label + " : " + tooltip);
    item.addActionListener(event -> action.run());
    return item;
  }

  private void openSecurity() {
    new AuthDialog(this, authService, true).setVisible(true);
  }

  private void logout() {
    int choice =
        JOptionPane.showConfirmDialog(
            this,
            Messages.get("logout.confirm"),
            Messages.get("logout.title"),
            JOptionPane.YES_NO_OPTION,
            JOptionPane.QUESTION_MESSAGE);
    if (choice != JOptionPane.YES_OPTION) return;
    // No background work for a signed-out profile; the cycle restarts after the next sign-in.
    notificationScheduler.stop();
    setVisible(false);
    try {
      new RememberedSessionStore().clear();
      authService.revokeRememberedSession();
    } catch (Exception exception) {
      JOptionPane.showMessageDialog(
          this,
          Messages.format("logout.error", exception.getMessage()),
          Messages.get("logout.error.title"),
          JOptionPane.ERROR_MESSAGE);
      notificationScheduler.start();
      setVisible(true);
      return;
    }
    StartupSplash authHost = new StartupSplash();
    authHost.setVisible(true);
    AuthDialog dialog = new AuthDialog(authHost, authService, false, DatabaseManager.getInstance());
    dialog.setVisible(true);
    authHost.dispose();
    if (dialog.isRestoreRequested()) {
      JOptionPane.showMessageDialog(
          null,
          Messages.get("auth.restore.restart"),
          Messages.get("auth.restore.title"),
          JOptionPane.INFORMATION_MESSAGE);
      dispose();
      return;
    }
    if (dialog.isAuthenticated()) {
      if (dialog.isRememberMeSelected()) {
        try {
          new RememberedSessionStore()
              .save(authService.createRememberedSession(dialog.authenticatedEmail()));
        } catch (Exception exception) {
          JOptionPane.showMessageDialog(
              this,
              Messages.format("login.remember.error", exception.getMessage()),
              Messages.get("login.error.title"),
              JOptionPane.ERROR_MESSAGE);
          dispose();
          return;
        }
      }
      refreshAccountAvatar();
      // First cycle at once: notifications due for this profile, then its unread count.
      notificationScheduler.start();
      navigateTo("Dashboard");
      setVisible(true);
    } else {
      dispose();
    }
  }
}
