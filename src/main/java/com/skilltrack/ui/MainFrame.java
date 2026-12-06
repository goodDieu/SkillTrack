package com.skilltrack.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.skilltrack.config.DatabaseManager;
import com.skilltrack.controller.AppController;
import com.skilltrack.dao.UtilisateurDaoJdbc;
import com.skilltrack.model.TemplateAsset;
import com.skilltrack.model.TemplateImageSlot;
import com.skilltrack.model.TemplateStyle;
import com.skilltrack.model.Utilisateur;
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
import javax.swing.border.EmptyBorder;

public final class MainFrame extends JFrame {
  private final CardLayout cards = new CardLayout();
  private final JPanel content = new JPanel(cards);
  private final AppController controller;
  private final UtilisateurService utilisateurService;
  private final AuthService authService;
  private TemplateStyle currentStyle = AppThemePalette.loadSavedStyle();
  private BufferedImage accountAvatar;
  private JPanel navigation;
  private JPanel sidebar;
  private JPanel brand;
  private JPanel sidebarFooter;
  private JPanel workspace;
  private JPanel pageArea;
  private JPanel topbar;
  private JPanel appFooter;
  private JButton themeButton;
  private JButton accountButton;
  private DashboardPanel dashboardPanel;
  private ChallengesPanel challengesPanel;
  private CareerPanel careerPanel;
  private StudioPanel studioPanel;
  private ProgrammesPanel programmesPanel;
  private SettingsPanel settingsPanel;
  private NotificationsPanel notificationsPanel;
  private String currentScreen = "Dashboard";

  public MainFrame() {
    super(Messages.get("app.name"));
    setIconImages(AppLogo.createWindowIcons());
    AppThemePalette.applyToFlatLaf(currentStyle);
    setMinimumSize(new Dimension(1024, 700));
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
            event -> navigateTo("Défis"),
            javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_F, InputEvent.CTRL_DOWN_MASK),
            JComponent.WHEN_IN_FOCUSED_WINDOW);
  }

  private Color currentAccent() {
    return AppThemePalette.forStyle(currentStyle).accent();
  }

  private Color currentSidebarBackground() {
    return AppThemePalette.forStyle(currentStyle).sidebar();
  }

  private JPanel buildSidebar() {
    JPanel panel = new JPanel(new BorderLayout());
    panel.setPreferredSize(new Dimension(252, 700));
    panel.setBackground(currentSidebarBackground());
    panel.setBorder(
        BorderFactory.createMatteBorder(
            0, 0, 0, 1, AppThemePalette.forStyle(currentStyle).border()));

    brand = new JPanel(new BorderLayout(12, 0));
    brand.setOpaque(false);
    brand.setBorder(BorderFactory.createEmptyBorder(24, 22, 24, 18));
    brand.add(new JLabel(AppLogo.createIcon(44)), BorderLayout.WEST);
    JPanel brandText = new JPanel();
    brandText.setOpaque(false);
    brandText.setLayout(new BoxLayout(brandText, BoxLayout.Y_AXIS));
    JLabel brandName = new JLabel("SkillTrack");
    brandName.setFont(brandName.getFont().deriveFont(Font.BOLD, 18f));
    JLabel brandSubtitle = new JLabel(Messages.get("brand.subtitle"));
    brandSubtitle.setFont(brandSubtitle.getFont().deriveFont(Font.BOLD, 9f));
    brandSubtitle.setForeground(UIManager.getColor("Label.disabledForeground"));
    brandText.add(brandName);
    brandText.add(Box.createVerticalStrut(3));
    brandText.add(brandSubtitle);
    brand.add(brandText, BorderLayout.CENTER);

    navigation = new JPanel();
    navigation.setOpaque(false);
    navigation.setLayout(new BoxLayout(navigation, BoxLayout.Y_AXIS));
    navigation.setBorder(BorderFactory.createEmptyBorder(8, 14, 12, 14));
    JLabel sectionTitle = new JLabel(Messages.get("sidebar.section"));
    sectionTitle.setFont(sectionTitle.getFont().deriveFont(Font.BOLD, 10f));
    sectionTitle.setForeground(UIManager.getColor("Label.disabledForeground"));
    sectionTitle.setBorder(BorderFactory.createEmptyBorder(4, 12, 12, 0));
    sectionTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
    navigation.add(sectionTitle);
    String[] screens = {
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
    for (String screen : screens) {
      JButton button = navigationButton(screen);
      button.addActionListener(e -> navigateTo(screen));
      navigation.add(button);
      navigation.add(Box.createVerticalStrut(4));
    }
    selectNavigation(navigation, "Dashboard");

    sidebarFooter = new JPanel(new BorderLayout());
    sidebarFooter.setOpaque(false);
    sidebarFooter.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(
                1, 0, 0, 0, AppThemePalette.forStyle(currentStyle).border()),
            BorderFactory.createEmptyBorder(14, 14, 18, 14)));
    themeButton = new JButton();
    JButton theme = themeButton;
    theme.setHorizontalAlignment(SwingConstants.LEFT);
    theme.setIconTextGap(14);
    theme.setPreferredSize(new Dimension(220, 44));
    theme.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
    theme.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
    theme.setFocusPainted(false);
    theme.setContentAreaFilled(true);
    theme.setOpaque(true);
    theme.putClientProperty("JButton.buttonType", "borderless");
    updateThemeButton();
    theme.getAccessibleContext().setAccessibleName(Messages.get("theme.accessible"));
    theme.addMouseListener(
        new java.awt.event.MouseAdapter() {
          @Override
          public void mouseEntered(java.awt.event.MouseEvent event) {
            theme.setBackground(mix(currentSidebarBackground(), currentAccent(), 0.10));
          }

          @Override
          public void mouseExited(java.awt.event.MouseEvent event) {
            theme.setBackground(currentSidebarBackground());
          }
        });
    theme.addActionListener(e -> applyAppStyle(AppThemePalette.toggleLightDark(currentStyle)));
    JPanel footerContent = new JPanel();
    footerContent.setOpaque(false);
    footerContent.setLayout(new BoxLayout(footerContent, BoxLayout.Y_AXIS));
    footerContent.add(theme);
    JLabel author = new JLabel(Messages.get("footer.sidebar"));
    author.setFont(author.getFont().deriveFont(Font.BOLD, 9f));
    author.setForeground(UIManager.getColor("Label.disabledForeground"));
    author.setBorder(BorderFactory.createEmptyBorder(14, 12, 0, 0));
    footerContent.add(author);
    sidebarFooter.add(footerContent, BorderLayout.CENTER);

    panel.add(brand, BorderLayout.NORTH);
    panel.add(navigation, BorderLayout.CENTER);
    panel.add(sidebarFooter, BorderLayout.SOUTH);
    return panel;
  }

  private JButton navigationButton(String label) {
    String translatedLabel = Messages.get(Messages.navigationKey(label));
    JButton button = new JButton(translatedLabel);
    button.putClientProperty("navigation.screen", label);
    button.putClientProperty("navigation.icon", navigationIcon(label));
    button.setToolTipText(Messages.format("nav.open", translatedLabel));
    button.getAccessibleContext().setAccessibleName(button.getToolTipText());
    button.setAlignmentX(Component.LEFT_ALIGNMENT);
    button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
    button.setMinimumSize(new Dimension(0, 46));
    button.setPreferredSize(new Dimension(220, 46));
    button.setHorizontalAlignment(SwingConstants.LEFT);
    button.setIconTextGap(14);
    button.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
    button.setContentAreaFilled(true);
    button.setOpaque(true);
    button.setFocusPainted(false);
    button.setBackground(currentSidebarBackground());
    button.putClientProperty("JButton.buttonType", "borderless");
    button.addMouseListener(
        new java.awt.event.MouseAdapter() {
          @Override
          public void mouseEntered(java.awt.event.MouseEvent event) {
            if (!Boolean.TRUE.equals(button.getClientProperty("JButton.selected"))) {
              button.setBackground(mix(currentSidebarBackground(), currentAccent(), 0.10));
            }
          }

          @Override
          public void mouseExited(java.awt.event.MouseEvent event) {
            if (!Boolean.TRUE.equals(button.getClientProperty("JButton.selected"))) {
              button.setBackground(currentSidebarBackground());
            }
          }
        });
    return button;
  }

  private void selectNavigation(JPanel navigation, String selectedLabel) {
    Color accent = currentAccent();
    Color sidebarBg = currentSidebarBackground();
    for (java.awt.Component component : navigation.getComponents()) {
      if (component instanceof JButton button) {
        boolean selected = selectedLabel.equals(button.getClientProperty("navigation.screen"));
        button.setIcon(
            new AppIcon(
                (AppIcon.Name) button.getClientProperty("navigation.icon"),
                selected ? accent : UIManager.getColor("Label.disabledForeground"),
                21));
        button.putClientProperty("JButton.selected", selected);
        button.setForeground(selected ? accent : UIManager.getColor("Button.foreground"));
        button.setBackground(selected ? mix(sidebarBg, accent, 0.15) : sidebarBg);
        button.setFont(button.getFont().deriveFont(selected ? Font.BOLD : Font.PLAIN));
      }
    }
  }

  private AppIcon.Name navigationIcon(String label) {
    return switch (label) {
      case "Dashboard" -> AppIcon.Name.DASHBOARD;
      case "Défis" -> AppIcon.Name.CHALLENGE;
      case "Objectifs" -> AppIcon.Name.GOAL;
      case "Méthodes" -> AppIcon.Name.METHOD;
      case "Carrière" -> AppIcon.Name.CAREER;
      case "Programmes" -> AppIcon.Name.PROGRAMME;
      case "Studio" -> AppIcon.Name.STUDIO;
      case "Notifications" -> AppIcon.Name.NOTIFICATION;
      default -> AppIcon.Name.SETTINGS;
    };
  }

  private Color mix(Color base, Color accent, double ratio) {
    return new Color(
        (int) Math.round(base.getRed() * (1 - ratio) + accent.getRed() * ratio),
        (int) Math.round(base.getGreen() * (1 - ratio) + accent.getGreen() * ratio),
        (int) Math.round(base.getBlue() * (1 - ratio) + accent.getBlue() * ratio));
  }

  private JPanel buildTopbar() {
    topbar = new JPanel(new BorderLayout(16, 0));
    topbar.setBackground(AppThemePalette.forStyle(currentStyle).surface());
    topbar.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(
                0, 0, 1, 0, AppThemePalette.forStyle(currentStyle).border()),
            BorderFactory.createEmptyBorder(14, 28, 14, 28)));
    JPanel heading = new JPanel();
    heading.setOpaque(false);
    heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
    JLabel title = new JLabel(Messages.get("topbar.title"));
    title.setFont(title.getFont().deriveFont(Font.BOLD, 17f));
    JLabel subtitle = new JLabel(Messages.get("topbar.subtitle"));
    subtitle.setForeground(UIManager.getColor("Label.disabledForeground"));
    heading.add(title);
    heading.add(Box.createVerticalStrut(3));
    heading.add(subtitle);

    JPanel accountArea = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
    accountArea.setOpaque(false);
    JLabel localStatus = new JLabel(Messages.get("topbar.local"));
    localStatus.setForeground(UIManager.getColor("Label.disabledForeground"));
    accountButton = buildAccountButton();
    accountArea.add(localStatus);
    accountArea.add(accountButton);
    topbar.add(heading, BorderLayout.WEST);
    topbar.add(accountArea, BorderLayout.EAST);
    return topbar;
  }

  private JButton buildAccountButton() {
    String profileName = currentProfileName();
    JButton button =
        new JButton("") {
          @Override
          protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
              AvatarHelper.paintCircularAvatar(
                  g,
                  accountAvatar,
                  initials(currentProfileName()),
                  currentAccent(),
                  2,
                  2,
                  Math.min(getWidth(), getHeight()) - 4);
              g.setRenderingHint(
                  RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
              g.setColor(new Color(55, 197, 126));
              g.fillOval(getWidth() - 14, getHeight() - 14, 11, 11);
              g.setColor(Color.WHITE);
              g.setStroke(new BasicStroke(1.5f));
              g.drawOval(getWidth() - 14, getHeight() - 14, 11, 11);
            } finally {
              g.dispose();
            }
          }
        };
    button.setFont(button.getFont().deriveFont(Font.BOLD, 13f));
    button.setForeground(Color.WHITE);
    button.setBackground(currentAccent());
    button.setPreferredSize(new Dimension(44, 44));
    button.setMinimumSize(new Dimension(44, 44));
    button.setMaximumSize(new Dimension(44, 44));
    button.setBorder(BorderFactory.createEmptyBorder());
    button.setOpaque(false);
    button.setContentAreaFilled(false);
    button.setFocusPainted(false);
    button.setToolTipText(Messages.get("account.menu.tooltip"));
    button
        .getAccessibleContext()
        .setAccessibleName(Messages.format("account.menu.name", profileName));
    button.addActionListener(event -> {
      JPopupMenu menu = new JPopupMenu();
      menu.add(menuHeading(currentProfileName()));
      menu.addSeparator();
      menu.add(
          menuItem(
              Messages.get("account.menu.profile"),
              Messages.get("account.menu.profile.tooltip"),
              this::openProfile));
      menu.add(
          menuItem(
              Messages.get("account.menu.objectives"),
              Messages.get("account.menu.objectives.tooltip"),
              () -> navigateTo("Objectifs")));
      menu.add(
          menuItem(
              Messages.get("account.menu.career"),
              Messages.get("account.menu.career.tooltip"),
              () -> navigateTo("Carrière")));
      menu.addSeparator();
      menu.add(
          menuItem(
              Messages.get("account.menu.security"),
              Messages.get("account.menu.security.tooltip"),
              this::openSecurity));
      menu.addSeparator();
      menu.add(
          menuItem(
              Messages.get("account.menu.logout"),
              Messages.get("account.menu.logout.tooltip"),
              this::logout));
      menu.show(button, 0, button.getHeight());
    });
    return button;
  }

  private JPanel buildAppFooter() {
    JPanel footer = new JPanel(new BorderLayout());
    footer.setBackground(AppThemePalette.forStyle(currentStyle).surface());
    footer.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(
                1, 0, 0, 0, AppThemePalette.forStyle(currentStyle).border()),
            BorderFactory.createEmptyBorder(9, 28, 9, 28)));
    JLabel privacy = new JLabel(Messages.get("footer.privacy"));
    privacy.setForeground(UIManager.getColor("Label.disabledForeground"));
    JLabel version = new JLabel(Messages.get("footer.author"));
    version.setForeground(UIManager.getColor("Label.disabledForeground"));
    footer.add(privacy, BorderLayout.WEST);
    footer.add(version, BorderLayout.EAST);
    return footer;
  }

  private void applyAppStyle(TemplateStyle style) {
    Color previousMuted = UIManager.getColor("Label.disabledForeground");
    currentStyle = style == null ? TemplateStyle.PAPER_CUTOUT : style;
    AppThemePalette.saveStylePreference(currentStyle);
    AppThemePalette.applyToFlatLaf(currentStyle);
    FlatLaf.updateUI();
    applyChromeColors(previousMuted);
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
    applyChromeColors(null);
  }

  private void applyChromeColors(Color previousMuted) {
    AppThemePalette.Palette palette = AppThemePalette.forStyle(currentStyle);
    Color surface = palette.surface();
    Color border = palette.border();
    applyThemeColors(getContentPane(), surface, previousMuted);
    if (sidebar != null) {
      sidebar.setBackground(palette.sidebar());
      sidebar.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, border));
    }
    if (sidebarFooter != null) {
      sidebarFooter.setBorder(
          BorderFactory.createCompoundBorder(
              BorderFactory.createMatteBorder(1, 0, 0, 0, border),
              BorderFactory.createEmptyBorder(14, 14, 18, 14)));
    }
    if (workspace != null) {
      workspace.setBackground(palette.canvas());
    }
    if (pageArea != null) {
      pageArea.setBackground(palette.canvas());
    }
    if (topbar != null) {
      topbar.setBackground(surface);
      topbar.setBorder(
          BorderFactory.createCompoundBorder(
              BorderFactory.createMatteBorder(0, 0, 1, 0, border),
              BorderFactory.createEmptyBorder(14, 28, 14, 28)));
    }
    if (appFooter != null) {
      appFooter.setBackground(surface);
      appFooter.setBorder(
          BorderFactory.createCompoundBorder(
              BorderFactory.createMatteBorder(1, 0, 0, 0, border),
              BorderFactory.createEmptyBorder(9, 28, 9, 28)));
    }
    if (dashboardPanel != null) dashboardPanel.refreshThemeColors();
    if (challengesPanel != null) challengesPanel.refreshThemeColors();
    if (careerPanel != null) careerPanel.refreshThemeColors();
    if (programmesPanel != null) programmesPanel.refreshThemeColors();
    if (studioPanel != null) studioPanel.refreshThemeColors();
    if (settingsPanel != null) settingsPanel.refreshThemeColors();
    if (navigation != null) {
      selectNavigation(navigation, currentScreen);
    }
    if (accountButton != null) {
      accountButton.setForeground(Color.WHITE);
      accountButton.setBackground(palette.accent());
      accountButton.setBorder(BorderFactory.createEmptyBorder());
      accountButton.setOpaque(false);
      accountButton.setContentAreaFilled(false);
      accountButton.repaint();
    }
    updateThemeButton();
    revalidate();
    repaint();
  }

  private void updateThemeButton() {
    if (themeButton == null) return;
    boolean dark = UIManager.getLookAndFeel() instanceof FlatDarkLaf;
    themeButton.setIcon(
        new AppIcon(
            dark ? AppIcon.Name.SUN : AppIcon.Name.MOON,
            UIManager.getColor("Label.disabledForeground"),
            20));
    themeButton.setText(
        Messages.format("theme.change", Messages.get(dark ? "theme.light" : "theme.dark")));
    themeButton.setBackground(currentSidebarBackground());
    themeButton.setToolTipText(themeButton.getText());
    themeButton.getAccessibleContext().setAccessibleName(themeButton.getToolTipText());
  }

  private void applyThemeColors(Component component, Color surface, Color previousMuted) {
    if (component instanceof JPanel panel && panel.isOpaque()) panel.setBackground(surface);
    if (component instanceof JViewport viewport && viewport.isOpaque()) {
      viewport.setBackground(surface);
    }
    if (component instanceof JScrollPane scrollPane) {
      if (scrollPane.isOpaque()) {
        scrollPane.setBackground(surface);
      }
      if (!(scrollPane.getBorder() instanceof EmptyBorder)) {
        scrollPane.setBorder(AppThemePalette.scrollPaneBorder(currentStyle));
      }
    }
    if (component instanceof JComponent swingComponent
        && previousMuted != null
        && previousMuted.equals(swingComponent.getForeground())) {
      swingComponent.setForeground(UIManager.getColor("Label.disabledForeground"));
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
        applyThemeColors(child, surface, previousMuted);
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
    content.add(new ObjectivesPanel(controller, utilisateurService), "Objectifs");
    content.add(new MethodsPanel(controller, utilisateurService), "Méthodes");
    careerPanel = createCareerPanel();
    content.add(careerPanel, "Carrière");
    programmesPanel = new ProgrammesPanel(controller, utilisateurService);
    content.add(programmesPanel, "Programmes");
    studioPanel =
        new StudioPanel(
            controller, utilisateurService, this::applyAppStyle, this::refreshAccountAvatar);
    content.add(studioPanel, "Studio");
    notificationsPanel = new NotificationsPanel(controller, utilisateurService, loadNotifications);
    content.add(notificationsPanel, "Notifications");
    settingsPanel =
        new SettingsPanel(
            this::setTheme, DatabaseManager.getInstance(), ignored -> rebuildLocalizedUi(false));
    content.add(settingsPanel, "Paramètres");

    sidebar = buildSidebar();
    workspace = new JPanel(new BorderLayout(0, 0));
    workspace.add(buildTopbar(), BorderLayout.NORTH);
    pageArea = new JPanel(new BorderLayout());
    pageArea.setBorder(BorderFactory.createEmptyBorder(24, 28, 20, 28));
    pageArea.add(content, BorderLayout.CENTER);
    workspace.add(pageArea, BorderLayout.CENTER);
    appFooter = buildAppFooter();
    workspace.add(appFooter, BorderLayout.SOUTH);

    getContentPane().removeAll();
    add(sidebar, BorderLayout.WEST);
    add(workspace, BorderLayout.CENTER);
    cards.show(content, currentScreen);
    if ("Notifications".equals(currentScreen)) notificationsPanel.loadIfNeeded();
    selectNavigation(navigation, currentScreen);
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
    if ("Notifications".equals(screen)) notificationsPanel.loadIfNeeded();
    selectNavigation(navigation, screen);
    content.revalidate();
    content.repaint();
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
    String name = currentProfileName();
    accountButton
        .getAccessibleContext()
        .setAccessibleName(Messages.format("account.menu.name", name));
    accountButton.repaint();
    dashboardPanel.refreshProfileName();
  }

  private String currentProfileName() {
    return utilisateurService
        .findActive()
        .map(Utilisateur::nom)
        .orElse(Messages.get("account.name"));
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
    heading.setFont(heading.getFont().deriveFont(Font.BOLD, 13f));
    heading.setBorder(BorderFactory.createEmptyBorder(9, 14, 8, 20));
    heading.getAccessibleContext().setAccessibleName("Compte actif : " + name);
    return heading;
  }

  private JMenuItem menuItem(String label, String tooltip, Runnable action) {
    AppIcon.Name icon =
        switch (label) {
          case "Mon profil", "My profile" -> AppIcon.Name.PROFILE;
          case "Mes objectifs", "My objectives" -> AppIcon.Name.GOAL;
          case "Parcours professionnel", "Career path" -> AppIcon.Name.CAREER;
          case "Sécurité et mot de passe", "Security and password" -> AppIcon.Name.KEY;
          default -> AppIcon.Name.LOGOUT;
        };
    JMenuItem item =
        new JMenuItem(label, new AppIcon(icon, UIManager.getColor("Label.disabledForeground"), 18));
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
            "Voulez-vous vraiment fermer votre session SkillTrack ?",
            "Déconnexion",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.QUESTION_MESSAGE);
    if (choice != JOptionPane.YES_OPTION) return;
    setVisible(false);
    try {
      new RememberedSessionStore().clear();
      authService.revokeRememberedSession();
    } catch (Exception exception) {
      JOptionPane.showMessageDialog(
          this,
          "Impossible de fermer la session de manière sécurisée : " + exception.getMessage(),
          "Erreur de déconnexion",
          JOptionPane.ERROR_MESSAGE);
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
              "Impossible d’enregistrer la session mémorisée : " + exception.getMessage(),
              "Erreur de connexion",
              JOptionPane.ERROR_MESSAGE);
          dispose();
          return;
        }
      }
      refreshAccountAvatar();
      navigateTo("Dashboard");
      setVisible(true);
    } else {
      dispose();
    }
  }
}
