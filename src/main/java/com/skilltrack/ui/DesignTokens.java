package com.skilltrack.ui;

import java.awt.Color;
import java.awt.Font;
import javax.swing.UIManager;
import javax.swing.border.Border;

/**
 * Single source of truth for the visual language: 8 px spacing grid, one corner radius, one font
 * family with four text levels, and theme colors resolved from {@link AppThemePalette}.
 */
public final class DesignTokens {
  /** Spacing grid (multiples of 8, with a half step for tight inline gaps). */
  public static final int SPACE_XS = 4;

  public static final int SPACE_S = 8;
  public static final int SPACE_M = 16;
  public static final int SPACE_L = 24;
  public static final int SPACE_XL = 32;

  /** Uniform corner radius for cards, inputs, buttons and badges. */
  public static final int RADIUS = 8;

  /** All icons share one size. */
  public static final int ICON_SIZE = 16;

  public static final int CONTROL_HEIGHT = 32;
  public static final int SIDEBAR_WIDTH = 232;

  /**
   * Width of the collapsed sidebar: twice the x of the centre of the navigation icons, so the icons
   * are centred once collapsed and do not move while the width changes.
   */
  public static final int SIDEBAR_COLLAPSED_WIDTH = 2 * (SPACE_S + 4 + 10) + ICON_SIZE;

  /** Type scale: page title, section title, body, caption. */
  public static final int SIZE_PAGE_TITLE = 22;

  public static final int SIZE_SECTION_TITLE = 15;
  public static final int SIZE_BODY = 13;
  public static final int SIZE_CAPTION = 12;

  /** Large figures in metric cards. */
  public static final int SIZE_METRIC = 26;

  private DesignTokens() {}

  // ---- Fonts ----

  private static Font base() {
    Font font = UIManager.getFont("defaultFont");
    return font == null ? new Font(Font.DIALOG, Font.PLAIN, SIZE_BODY) : font;
  }

  public static Font pageTitleFont() {
    return base().deriveFont(Font.BOLD, (float) SIZE_PAGE_TITLE);
  }

  public static Font sectionTitleFont() {
    return base().deriveFont(Font.BOLD, (float) SIZE_SECTION_TITLE);
  }

  public static Font bodyFont() {
    return base().deriveFont(Font.PLAIN, (float) SIZE_BODY);
  }

  public static Font bodyStrongFont() {
    return base().deriveFont(Font.BOLD, (float) SIZE_BODY);
  }

  public static Font captionFont() {
    return base().deriveFont(Font.PLAIN, (float) SIZE_CAPTION);
  }

  public static Font captionStrongFont() {
    return base().deriveFont(Font.BOLD, (float) SIZE_CAPTION);
  }

  public static Font metricFont() {
    return base().deriveFont(Font.BOLD, (float) SIZE_METRIC);
  }

  // ---- Colors ----
  // Every accessor returns a ThemeColor: a color set on a component from these tokens follows the
  // theme when it changes at runtime (see ThemeColor.refreshAllWindows).

  public static AppThemePalette.Palette palette() {
    return AppThemePalette.currentPalette();
  }

  public static Color canvas() {
    return ThemeColor.of(ThemeColor.Role.CANVAS);
  }

  public static Color surface() {
    return ThemeColor.of(ThemeColor.Role.SURFACE);
  }

  public static Color sidebar() {
    return ThemeColor.of(ThemeColor.Role.SIDEBAR);
  }

  public static Color accent() {
    return ThemeColor.of(ThemeColor.Role.ACCENT);
  }

  public static Color onAccent() {
    return ThemeColor.of(ThemeColor.Role.ON_ACCENT);
  }

  public static Color text() {
    return ThemeColor.of(ThemeColor.Role.TEXT);
  }

  public static Color muted() {
    return ThemeColor.of(ThemeColor.Role.MUTED);
  }

  public static Color border() {
    return ThemeColor.of(ThemeColor.Role.BORDER);
  }

  public static Color success() {
    return ThemeColor.of(ThemeColor.Role.SUCCESS);
  }

  public static Color warning() {
    return ThemeColor.of(ThemeColor.Role.WARNING);
  }

  public static Color danger() {
    return ThemeColor.of(ThemeColor.Role.DANGER);
  }

  /** Very light accent tint for selected rows and navigation items. */
  public static Color accentSubtle() {
    return ThemeColor.of(ThemeColor.Role.ACCENT_SUBTLE);
  }

  /** Neutral tint used for hover states and secondary fills. */
  public static Color hover() {
    return ThemeColor.of(ThemeColor.Role.HOVER);
  }

  /** Background of text fields, combo boxes and spinners. */
  public static Color input() {
    return ThemeColor.of(ThemeColor.Role.INPUT);
  }

  /** Elevated layer for popup menus, drop-down lists and tooltips. */
  public static Color raised() {
    return ThemeColor.of(ThemeColor.Role.RAISED);
  }

  /**
   * Fill and text of the unread counter on the Notifications entry: the danger color of the
   * palette, with whichever of the surface and text colors reads best on it (at least 4.5:1 in
   * every theme).
   */
  public static Color counterBackground() {
    return danger();
  }

  public static Color counterForeground() {
    Color background = counterBackground();
    Color surface = surface();
    Color text = text();
    return contrastRatio(surface, background) >= contrastRatio(text, background) ? surface : text;
  }

  /** Background tint for a discreet badge of the given foreground color. */
  public static Color badgeBackground(Color foreground) {
    return mix(surface(), foreground, palette().dark() ? 0.20 : 0.10);
  }

  /**
   * Chart series colors: at most three, all derived from the accent and the neutral palette so that
   * charts stay quiet.
   */
  public static Color[] chartColors() {
    AppThemePalette.Palette p = palette();
    return new Color[] {
      p.accent(),
      mix(p.surface(), p.accent(), p.dark() ? 0.45 : 0.40),
      mix(p.surface(), p.text(), 0.22)
    };
  }

  // ---- Borders ----

  public static Border card() {
    return AppThemePalette.cardBorder(AppThemePalette.currentStyle());
  }

  public static Border card(int padding) {
    return AppThemePalette.cardBorder(
        AppThemePalette.currentStyle(), false, padding, padding, padding, padding);
  }

  public static Border card(boolean selected, int padding) {
    return AppThemePalette.cardBorder(
        AppThemePalette.currentStyle(), selected, padding, padding, padding, padding);
  }

  public static Border outline() {
    return AppThemePalette.scrollPaneBorder(AppThemePalette.currentStyle());
  }

  // ---- Color math ----

  public static Color mix(Color base, Color other, double ratio) {
    double r = Math.max(0.0, Math.min(1.0, ratio));
    return new Color(
        (int) Math.round(base.getRed() * (1 - r) + other.getRed() * r),
        (int) Math.round(base.getGreen() * (1 - r) + other.getGreen() * r),
        (int) Math.round(base.getBlue() * (1 - r) + other.getBlue() * r));
  }

  public static Color withAlpha(Color color, int alpha) {
    return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
  }

  /** WCAG 2.x contrast ratio between two opaque colors. */
  public static double contrastRatio(Color foreground, Color background) {
    double fg = relativeLuminance(foreground);
    double bg = relativeLuminance(background);
    return (Math.max(fg, bg) + 0.05) / (Math.min(fg, bg) + 0.05);
  }

  private static double relativeLuminance(Color color) {
    return 0.2126 * linearize(color.getRed() / 255.0)
        + 0.7152 * linearize(color.getGreen() / 255.0)
        + 0.0722 * linearize(color.getBlue() / 255.0);
  }

  private static double linearize(double channel) {
    return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
  }
}
