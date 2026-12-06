package com.skilltrack.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.util.function.Function;
import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.SwingUtilities;

/**
 * A palette color that remembers its role (text, muted, surface…), so that it can be resolved again
 * for the active theme. {@link DesignTokens} hands out such colors; after a theme switch {@link
 * #refreshAllWindows()} replaces every one of them that was set on a component, and borders and
 * icons resolve them at paint time through {@link #live(Color)}.
 *
 * <p>Equality is the one of {@link Color}: two colors with the same RGBA value are equal, whatever
 * their role.
 */
public final class ThemeColor extends Color {
  private static final long serialVersionUID = 1L;

  /** Semantic slots of the palette. */
  public enum Role {
    CANVAS(AppThemePalette.Palette::canvas),
    SURFACE(AppThemePalette.Palette::surface),
    SIDEBAR(AppThemePalette.Palette::sidebar),
    ACCENT(AppThemePalette.Palette::accent),
    ON_ACCENT(AppThemePalette.Palette::onAccent),
    BORDER(AppThemePalette.Palette::border),
    TEXT(AppThemePalette.Palette::text),
    MUTED(AppThemePalette.Palette::muted),
    SUCCESS(AppThemePalette.Palette::success),
    WARNING(AppThemePalette.Palette::warning),
    DANGER(AppThemePalette.Palette::danger),
    INPUT(AppThemePalette.Palette::input),
    RAISED(AppThemePalette.Palette::raised),
    ACCENT_SUBTLE(p -> DesignTokens.mix(p.surface(), p.accent(), p.dark() ? 0.18 : 0.10)),
    HOVER(p -> DesignTokens.mix(p.surface(), p.text(), 0.05));

    private final transient Function<AppThemePalette.Palette, Color> resolver;

    Role(Function<AppThemePalette.Palette, Color> resolver) {
      this.resolver = resolver;
    }

    Color resolve(AppThemePalette.Palette palette) {
      return resolver.apply(palette);
    }
  }

  private final Role role;

  private ThemeColor(Role role, Color value) {
    super(value.getRGB(), true);
    this.role = role;
  }

  /** The color of {@code role} in the active theme. */
  public static ThemeColor of(Role role) {
    return new ThemeColor(role, role.resolve(AppThemePalette.currentPalette()));
  }

  public Role role() {
    return role;
  }

  /** This role resolved for the active theme. */
  public ThemeColor current() {
    return of(role);
  }

  /**
   * Returns the value of {@code color} for the active theme when it is a {@link ThemeColor}, or
   * {@code color} unchanged otherwise. Used by borders and icons that keep a color for their whole
   * life.
   */
  public static Color live(Color color) {
    return color instanceof ThemeColor themeColor ? themeColor.current() : color;
  }

  /**
   * Updates the look and feel of every window (including hidden ones and cards that are not shown)
   * and re-resolves the theme colors set on their components.
   */
  public static void refreshAllWindows() {
    for (Window window : Window.getWindows()) {
      refreshTree(window);
    }
  }

  /**
   * Updates the look and feel of a component tree that may not belong to any window (a panel built
   * ahead of time, a popup menu) and re-resolves its theme colors.
   */
  public static void refreshTree(Component root) {
    if (root == null) return;
    SwingUtilities.updateComponentTreeUI(root);
    retint(root);
    root.repaint();
  }

  /** Re-resolves, for the active theme, the theme colors set on {@code component} and below. */
  public static void retint(Component component) {
    if (component.isForegroundSet() && component.getForeground() instanceof ThemeColor fg) {
      component.setForeground(fg.current());
    }
    if (component.isBackgroundSet() && component.getBackground() instanceof ThemeColor bg) {
      component.setBackground(bg.current());
    }
    if (component instanceof JMenu menu) {
      retint(menu.getPopupMenu());
    }
    if (component instanceof JComponent swing && swing.getComponentPopupMenu() != null) {
      retint(swing.getComponentPopupMenu());
    }
    if (component instanceof Container container) {
      for (Component child : container.getComponents()) {
        retint(child);
      }
    }
  }

  @Override
  public boolean equals(Object other) {
    return super.equals(other);
  }

  @Override
  public int hashCode() {
    return super.hashCode();
  }
}
