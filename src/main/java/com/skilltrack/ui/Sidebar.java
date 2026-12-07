package com.skilltrack.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Navigation column of the main window. It can be collapsed to its icons, by the user (button or
 * Ctrl+B, remembered between launches with the theme) or automatically while the window is narrower
 * than {@link #AUTO_COLLAPSE_BELOW}; the user's choice comes back when the window is wide again.
 *
 * <p>Icons keep the same x in both states and the collapsed width centres them, so only the width
 * changes during the short transition. Labels are hidden before the column narrows and shown once
 * it is wide again: no label is ever cut.
 */
final class Sidebar extends JPanel {
  static final int EXPANDED_WIDTH = DesignTokens.SIDEBAR_WIDTH;
  static final int COLLAPSED_WIDTH = DesignTokens.SIDEBAR_COLLAPSED_WIDTH;

  /** Window width under which the sidebar collapses on its own. */
  static final int AUTO_COLLAPSE_BELOW = 900;

  /** Smallest main window: with the sidebar collapsed, the content is as wide as at 1024 px. */
  static final int MIN_WINDOW_WIDTH = 860;

  static final int ANIMATION_MS = 150;

  /** Space between the sidebar edge and its rows (navigation, theme, toggle). */
  private static final int ROW_INSET = DesignTokens.SPACE_S + 4;

  /** Space between a row edge and its icon. */
  private static final int ITEM_INSET = 10;

  private static final int LOGO_SIZE = 28;

  /** Unread counter of the Notifications entry, expanded and collapsed. */
  private static final int COUNTER_HEIGHT = 18;

  private static final int COMPACT_COUNTER_HEIGHT = 14;
  private static final int COMPACT_COUNTER_FONT = 9;

  private final List<NavigationButton> items = new ArrayList<>();
  private final JLabel brandName = new JLabel(Messages.get("app.name"));
  private final JButton themeButton = new JButton();
  private final JButton toggleButton = new JButton();
  private final JLabel modeLabel = UiComponents.caption(Messages.get("footer.sidebar"));
  private final Runnable widenWindow;
  private final Timer timer = new Timer(15, event -> step());

  private boolean preferCollapsed = AppThemePalette.loadSidebarCollapsed();
  private boolean narrow;
  private boolean compact;
  private boolean animationEnabled = true;
  private int currentWidth;
  private int startWidth;
  private int targetWidth;
  private long startNanos;
  private Runnable afterAnimation = () -> {};
  private String themeText = "";

  /**
   * @param screens screen identifiers, in order; a separator goes before Notifications
   * @param onNavigate opens a screen
   * @param onToggleTheme switches between the light and dark themes
   * @param widenWindow makes the window wide enough for the expanded sidebar
   * @param narrowAtStart whether the window starts narrower than {@link #AUTO_COLLAPSE_BELOW}
   */
  Sidebar(
      String[] screens,
      Consumer<String> onNavigate,
      Runnable onToggleTheme,
      Runnable widenWindow,
      boolean narrowAtStart) {
    super(new BorderLayout());
    this.widenWindow = widenWindow;
    this.narrow = narrowAtStart;
    timer.setRepeats(true);

    JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    brand.setOpaque(false);
    // The logo is centred on the icon column, like the navigation icons.
    int logoLeft = ROW_INSET + ITEM_INSET + DesignTokens.ICON_SIZE / 2 - LOGO_SIZE / 2;
    brand.setBorder(
        BorderFactory.createEmptyBorder(
            DesignTokens.SPACE_L, logoLeft, DesignTokens.SPACE_L, DesignTokens.SPACE_M));
    brand.add(new JLabel(AppLogo.createIcon(LOGO_SIZE)));
    brandName.setFont(DesignTokens.sectionTitleFont());
    brandName.setBorder(BorderFactory.createEmptyBorder(0, DesignTokens.SPACE_S + 4, 0, 0));
    brand.add(brandName);

    JPanel navigation =
        new JPanel() {
          @Override
          protected void paintChildren(Graphics graphics) {
            super.paintChildren(graphics);
            // Collapsed, the counter may run past the row into the side margin: painted here.
            for (NavigationButton item : items) {
              if (item.compactMode) item.paintCounterFrom(this, graphics);
            }
          }
        };
    navigation.setOpaque(false);
    navigation.setLayout(new BoxLayout(navigation, BoxLayout.Y_AXIS));
    navigation.setBorder(BorderFactory.createEmptyBorder(0, ROW_INSET, 0, ROW_INSET));
    for (String screen : screens) {
      if ("Notifications".equals(screen)) {
        navigation.add(Box.createVerticalStrut(DesignTokens.SPACE_S));
        JSeparator separator = new JSeparator();
        separator.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        separator.setAlignmentX(Component.LEFT_ALIGNMENT);
        navigation.add(separator);
        navigation.add(Box.createVerticalStrut(DesignTokens.SPACE_S));
      }
      NavigationButton button = new NavigationButton(screen);
      button.addActionListener(event -> onNavigate.accept(screen));
      items.add(button);
      navigation.add(button);
      navigation.add(Box.createVerticalStrut(2));
    }

    JPanel footer = new JPanel();
    footer.setOpaque(false);
    footer.setLayout(new BoxLayout(footer, BoxLayout.Y_AXIS));
    footer.setBorder(
        BorderFactory.createEmptyBorder(
            DesignTokens.SPACE_S, ROW_INSET, DesignTokens.SPACE_M, ROW_INSET));
    rowButton(themeButton);
    themeButton.addActionListener(event -> onToggleTheme.run());
    rowButton(toggleButton);
    toggleButton.addActionListener(event -> toggle());
    // "Mode local" starts where the theme button text starts.
    JPanel toggleRow = new JPanel(new BorderLayout(DesignTokens.SPACE_S + 4 - ITEM_INSET, 0));
    toggleRow.setOpaque(false);
    toggleRow.setAlignmentX(Component.LEFT_ALIGNMENT);
    toggleRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, DesignTokens.CONTROL_HEIGHT + 4));
    toggleRow.add(toggleButton, BorderLayout.WEST);
    toggleRow.add(modeLabel, BorderLayout.CENTER);
    footer.add(themeButton);
    footer.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
    footer.add(toggleRow);

    add(brand, BorderLayout.NORTH);
    add(navigation, BorderLayout.CENTER);
    add(footer, BorderLayout.SOUTH);

    boolean collapsed = isCollapsed();
    currentWidth = collapsed ? COLLAPSED_WIDTH : EXPANDED_WIDTH;
    targetWidth = currentWidth;
    setCompact(collapsed);
    refreshThemeColors(false);
  }

  /** Buttons of the footer rows: icon at the same x as the navigation icons. */
  private static void rowButton(JButton button) {
    UiComponents.quiet(button);
    button.setHorizontalAlignment(SwingConstants.LEFT);
    button.setIconTextGap(DesignTokens.SPACE_S + 4);
    button.setAlignmentX(Component.LEFT_ALIGNMENT);
    button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
    button.setBorder(
        BorderFactory.createEmptyBorder(
            DesignTokens.SPACE_S, ITEM_INSET, DesignTokens.SPACE_S, 10));
  }

  /** True when only the icons are shown, or about to be. */
  boolean isCollapsed() {
    return preferCollapsed || narrow;
  }

  /** The user's own choice, kept between launches; the narrow window does not change it. */
  boolean isCollapsedByUser() {
    return preferCollapsed;
  }

  boolean isCompact() {
    return compact;
  }

  int currentWidth() {
    return currentWidth;
  }

  void setAnimationEnabled(boolean enabled) {
    animationEnabled = enabled;
  }

  /** Collapses or expands, as the button and Ctrl+B do. */
  void toggle() {
    if (isCollapsed()) {
      preferCollapsed = false;
      AppThemePalette.saveSidebarCollapsed(false);
      // Expanded in a narrow window, the content would get too little room: widen the window.
      if (narrow) widenWindow.run();
    } else {
      preferCollapsed = true;
      AppThemePalette.saveSidebarCollapsed(true);
    }
    update();
  }

  /** Called when the window is resized. */
  void setWindowWidth(int windowWidth) {
    boolean nowNarrow = windowWidth > 0 && windowWidth < AUTO_COLLAPSE_BELOW;
    if (nowNarrow == narrow) return;
    narrow = nowNarrow;
    update();
  }

  /**
   * Shows the number of unread notifications on the Notifications entry; nothing is shown at zero.
   */
  void setUnreadNotifications(int count) {
    for (NavigationButton item : items) {
      if ("Notifications".equals(item.screen)) item.setUnreadCount(count);
    }
  }

  int unreadNotifications() {
    for (NavigationButton item : items) {
      if ("Notifications".equals(item.screen)) return item.unreadCount();
    }
    return 0;
  }

  void select(String screen) {
    for (NavigationButton item : items) item.setSelected(screen.equals(item.screen));
  }

  /** Label of the theme button: "Passer au thème sombre" or "Passer au thème clair". */
  void showThemeAction(boolean dark) {
    themeButton.setIcon(
        new AppIcon(
            dark ? AppIcon.Name.SUN : AppIcon.Name.MOON,
            DesignTokens.muted(),
            DesignTokens.ICON_SIZE));
    themeText = Messages.format("theme.change", Messages.get(dark ? "theme.light" : "theme.dark"));
    themeButton.getAccessibleContext().setAccessibleName(themeText);
    applyCompactTexts();
  }

  void refreshThemeColors(boolean dark) {
    setBackground(DesignTokens.sidebar());
    setBorder(AppThemePalette.matte(0, 0, 0, 1, DesignTokens.border()));
    for (NavigationButton item : items) item.applyState();
    themeButton.setForeground(DesignTokens.muted());
    modeLabel.setForeground(DesignTokens.muted());
    showThemeAction(dark);
    showToggleState();
  }

  @Override
  public Dimension getPreferredSize() {
    return new Dimension(currentWidth, super.getPreferredSize().height);
  }

  @Override
  public Dimension getMinimumSize() {
    return new Dimension(currentWidth, super.getMinimumSize().height);
  }

  private void update() {
    boolean collapse = isCollapsed();
    showToggleState();
    if (collapse) {
      // Labels go before the column narrows, so none is ever cut.
      setCompact(true);
      animateTo(COLLAPSED_WIDTH, () -> {});
    } else {
      animateTo(EXPANDED_WIDTH, () -> setCompact(false));
    }
  }

  private void animateTo(int width, Runnable done) {
    timer.stop();
    targetWidth = width;
    afterAnimation = done;
    if (!animationEnabled || !isShowing() || currentWidth == width) {
      applyWidth(width);
      done.run();
      return;
    }
    startWidth = currentWidth;
    startNanos = System.nanoTime();
    timer.start();
  }

  private void step() {
    double progress = Math.min(1.0, (System.nanoTime() - startNanos) / (ANIMATION_MS * 1e6));
    double eased = 1 - Math.pow(1 - progress, 3);
    applyWidth((int) Math.round(startWidth + (targetWidth - startWidth) * eased));
    if (progress >= 1.0) {
      timer.stop();
      afterAnimation.run();
    }
  }

  private void applyWidth(int width) {
    currentWidth = width;
    revalidate();
    repaint();
  }

  private void setCompact(boolean value) {
    compact = value;
    brandName.setVisible(!value);
    modeLabel.setVisible(!value);
    for (NavigationButton item : items) item.setCompact(value);
    applyCompactTexts();
    revalidate();
    repaint();
  }

  private void applyCompactTexts() {
    themeButton.setText(compact ? null : themeText);
    themeButton.setToolTipText(compact ? themeText : Messages.get("theme.accessible"));
  }

  private void showToggleState() {
    boolean collapsed = isCollapsed();
    toggleButton.setIcon(
        new AppIcon(
            collapsed ? AppIcon.Name.SIDEBAR_EXPAND : AppIcon.Name.SIDEBAR_COLLAPSE,
            DesignTokens.muted(),
            DesignTokens.ICON_SIZE));
    String name = Messages.get(collapsed ? "sidebar.expand" : "sidebar.collapse");
    toggleButton.setToolTipText(Messages.format("sidebar.toggle.tooltip", name));
    toggleButton.getAccessibleContext().setAccessibleName(name);
  }

  JButton toggleButton() {
    return toggleButton;
  }

  JButton themeButton() {
    return themeButton;
  }

  List<NavigationButton> items() {
    return List.copyOf(items);
  }

  private static AppIcon.Name navigationIcon(String screen) {
    return switch (screen) {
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

  /** Sidebar entry: icon and label, rounded neutral highlight when hovered or selected. */
  static final class NavigationButton extends JButton {
    private final String screen;
    private final String label;
    private boolean selected;
    private boolean hovered;
    private boolean compactMode;
    private int unreadCount;

    NavigationButton(String screen) {
      super(Messages.get(Messages.navigationKey(screen)));
      this.screen = screen;
      this.label = getText();
      applyTexts();
      setAlignmentX(Component.LEFT_ALIGNMENT);
      setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
      setPreferredSize(new Dimension(200, 36));
      setHorizontalAlignment(SwingConstants.LEFT);
      setIconTextGap(DesignTokens.SPACE_S + 4);
      setBorder(BorderFactory.createEmptyBorder(0, ITEM_INSET, 0, ITEM_INSET));
      setContentAreaFilled(false);
      setOpaque(false);
      setFocusPainted(false);
      setRolloverEnabled(true);
      addFocusListener(
          new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent event) {
              repaint();
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent event) {
              repaint();
            }
          });
      getModel()
          .addChangeListener(event -> {
            boolean rollover = getModel().isRollover();
            if (rollover != hovered) {
              hovered = rollover;
              repaint();
            }
          });
      applyState();
    }

    String screen() {
      return screen;
    }

    String label() {
      return label;
    }

    /** Icon only, with the screen name as tooltip; the accessible name does not change. */
    void setCompact(boolean value) {
      compactMode = value;
      setText(value ? null : label);
      applyTexts();
      repaint();
    }

    int unreadCount() {
      return unreadCount;
    }

    void setUnreadCount(int count) {
      int value = Math.max(0, count);
      if (value == unreadCount) return;
      unreadCount = value;
      applyTexts();
      repaint();
      if (getParent() != null) getParent().repaint();
    }

    /** "3", or "99+" above 99; empty when there is nothing unread. */
    String counterText() {
      if (unreadCount <= 0) return "";
      return unreadCount > 99 ? "99+" : Integer.toString(unreadCount);
    }

    /** "3 non lues", or empty when there is nothing unread. */
    private String unreadText() {
      if (unreadCount <= 0) return "";
      return unreadCount == 1
          ? Messages.get("nav.unread.one")
          : Messages.format("nav.unread.many", Integer.toString(unreadCount));
    }

    /** The label with the unread count, as announced: "Notifications, 3 non lues". */
    String labelWithCount() {
      return unreadCount <= 0 ? label : label + ", " + unreadText();
    }

    private void applyTexts() {
      String open = Messages.format("nav.open", label);
      if (unreadCount > 0) open = open + ", " + unreadText();
      getAccessibleContext().setAccessibleName(open);
      setToolTipText(compactMode ? labelWithCount() : open);
    }

    /** Bounds of the unread counter in button coordinates, or null when it is hidden. */
    Rectangle counterBounds() {
      if (unreadCount <= 0) return null;
      java.awt.FontMetrics metrics = getFontMetrics(counterFont());
      int height = compactMode ? COMPACT_COUNTER_HEIGHT : COUNTER_HEIGHT;
      int padding = compactMode ? 2 : 6;
      int width = Math.max(height, metrics.stringWidth(counterText()) + 2 * padding);
      if (!compactMode) {
        // Right of the label, at the end of the row.
        return new Rectangle(
            getWidth() - ITEM_INSET - width, (getHeight() - height) / 2, width, height);
      }
      // Top right of the icon, mostly above it; a long count runs into the side margin.
      int iconTop = (getHeight() - DesignTokens.ICON_SIZE) / 2;
      int iconRight = getInsets().left + DesignTokens.ICON_SIZE;
      int x = Math.min(iconRight - height / 2, getWidth() + ROW_INSET - 2 - width);
      int y = Math.max(0, iconTop - height / 2 - 1);
      return new Rectangle(x, y, width, height);
    }

    private Font counterFont() {
      Font base = DesignTokens.captionStrongFont();
      return compactMode ? base.deriveFont((float) COMPACT_COUNTER_FONT) : base;
    }

    private void paintCounter(Graphics2D g, Rectangle bounds) {
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(
          RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      if (compactMode) {
        // A thin ring of the row color keeps the icon readable under the counter.
        g.setColor(rowBackground());
        g.fillRoundRect(
            bounds.x - 1,
            bounds.y - 1,
            bounds.width + 2,
            bounds.height + 2,
            bounds.height + 2,
            bounds.height + 2);
      }
      g.setColor(DesignTokens.counterBackground());
      g.fillRoundRect(
          bounds.x, bounds.y, bounds.width, bounds.height, bounds.height, bounds.height);
      g.setColor(DesignTokens.counterForeground());
      g.setFont(counterFont());
      java.awt.FontMetrics metrics = g.getFontMetrics();
      String text = counterText();
      int textX = bounds.x + (bounds.width - metrics.stringWidth(text) + 1) / 2;
      int textY = bounds.y + (bounds.height - metrics.getHeight()) / 2 + metrics.getAscent();
      g.drawString(text, textX, textY);
    }

    /** Paints the collapsed counter on {@code parent}, whose graphics may go past this row. */
    void paintCounterFrom(java.awt.Container parent, Graphics graphics) {
      Rectangle counter = counterBounds();
      if (counter == null || !isVisible()) return;
      Rectangle inParent = SwingUtilities.convertRectangle(this, counter, parent);
      Graphics2D g = (Graphics2D) graphics.create();
      try {
        paintCounter(g, inParent);
      } finally {
        g.dispose();
      }
    }

    private Color rowBackground() {
      if (selected) return DesignTokens.accentSubtle();
      if (hovered) return DesignTokens.hover();
      return DesignTokens.sidebar();
    }

    @Override
    public boolean isSelected() {
      return selected;
    }

    @Override
    public void setSelected(boolean selected) {
      this.selected = selected;
      applyState();
      repaint();
    }

    @Override
    public void updateUI() {
      super.updateUI();
      if (screen != null) {
        setContentAreaFilled(false);
        setBorder(BorderFactory.createEmptyBorder(0, ITEM_INSET, 0, ITEM_INSET));
        applyState();
        setCompact(compactMode);
      }
    }

    void applyState() {
      setIcon(
          new AppIcon(
              navigationIcon(screen),
              selected ? DesignTokens.accent() : DesignTokens.muted(),
              DesignTokens.ICON_SIZE));
      setForeground(selected ? DesignTokens.text() : DesignTokens.muted());
      setFont(selected ? DesignTokens.bodyStrongFont() : DesignTokens.bodyFont());
      putClientProperty("JButton.selected", selected);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
      if (selected || hovered) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
          g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
          g.setColor(selected ? DesignTokens.accentSubtle() : DesignTokens.hover());
          int arc = DesignTokens.RADIUS * 2;
          g.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
        } finally {
          g.dispose();
        }
      }
      super.paintComponent(graphics);
      Rectangle counter = compactMode ? null : counterBounds();
      if (counter != null) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
          paintCounter(g, counter);
        } finally {
          g.dispose();
        }
      }
      if (isFocusOwner()) {
        // Keyboard focus stays visible, also when only the icon is shown.
        Graphics2D g = (Graphics2D) graphics.create();
        try {
          g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
          g.setColor(DesignTokens.accent());
          g.setStroke(new java.awt.BasicStroke(2f));
          int arc = DesignTokens.RADIUS * 2;
          g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, arc, arc);
        } finally {
          g.dispose();
        }
      }
    }
  }
}
