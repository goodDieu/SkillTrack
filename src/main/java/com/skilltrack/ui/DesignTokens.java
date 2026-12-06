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

  public static AppThemePalette.Palette palette() {
    return AppThemePalette.currentPalette();
  }

  public static Color canvas() {
    return palette().canvas();
  }

  public static Color surface() {
    return palette().surface();
  }

  public static Color sidebar() {
    return palette().sidebar();
  }

  public static Color accent() {
    return palette().accent();
  }

  public static Color onAccent() {
    return palette().onAccent();
  }

  public static Color text() {
    return palette().text();
  }

  public static Color muted() {
    return palette().muted();
  }

  public static Color border() {
    return palette().border();
  }

  public static Color success() {
    return palette().success();
  }

  public static Color warning() {
    return palette().warning();
  }

  public static Color danger() {
    return palette().danger();
  }

  /** Very light accent tint for selected rows and navigation items. */
  public static Color accentSubtle() {
    return mix(surface(), accent(), palette().dark() ? 0.18 : 0.10);
  }

  /** Neutral tint used for hover states and secondary fills. */
  public static Color hover() {
    return mix(surface(), text(), 0.05);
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
