package com.skilltrack.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.skilltrack.Main;
import com.skilltrack.model.TemplateStyle;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.Locale;
import java.util.Objects;
import java.util.prefs.Preferences;
import javax.swing.BorderFactory;
import javax.swing.UIManager;
import javax.swing.border.AbstractBorder;
import javax.swing.border.Border;

/**
 * Live Swing/FlatLaf visual theme engine backing SkillTrack's 4 customizable styles (Paper Cutout,
 * Mineral Plum, Vector, Claymation) and soft rounded card borders.
 */
public final class AppThemePalette {
  private static final String STYLE_KEY = "uiStyle";
  private static final String LAST_LIGHT_STYLE_KEY = "uiLastLightStyle";
  private static final String DARK_THEME_KEY = "darkTheme";
  private static volatile Preferences preferences = Preferences.userNodeForPackage(Main.class);
  private static volatile TemplateStyle currentStyle = TemplateStyle.PAPER_CUTOUT;

  private AppThemePalette() {}

  static void usePreferencesForTesting(Preferences testPreferences) {
    preferences = Objects.requireNonNull(testPreferences);
  }

  static void resetPreferences() {
    preferences = Preferences.userNodeForPackage(Main.class);
  }

  public static TemplateStyle loadSavedStyle() {
    String stored = preferences.get(STYLE_KEY, null);
    if (stored != null && !stored.isBlank()) {
      currentStyle = TemplateStyle.fromStorage(stored);
      return currentStyle;
    }
    boolean dark = preferences.getBoolean(DARK_THEME_KEY, true);
    currentStyle = dark ? TemplateStyle.MOTION_3D : TemplateStyle.PAPER_CUTOUT;
    return currentStyle;
  }

  public static void saveStylePreference(TemplateStyle style) {
    TemplateStyle safe = style == null ? TemplateStyle.PAPER_CUTOUT : style;
    currentStyle = safe;
    preferences.put(STYLE_KEY, safe.name());
    boolean dark = forStyle(safe).dark();
    preferences.putBoolean(DARK_THEME_KEY, dark);
    if (!dark) {
      preferences.put(LAST_LIGHT_STYLE_KEY, safe.name());
    }
  }

  public static TemplateStyle toggleLightDark(TemplateStyle active) {
    TemplateStyle safe = active == null ? currentStyle() : active;
    if (forStyle(safe).dark()) {
      String lastLight = preferences.get(LAST_LIGHT_STYLE_KEY, TemplateStyle.PAPER_CUTOUT.name());
      TemplateStyle candidate = TemplateStyle.fromStorage(lastLight);
      return forStyle(candidate).dark() ? TemplateStyle.PAPER_CUTOUT : candidate;
    }
    preferences.put(LAST_LIGHT_STYLE_KEY, safe.name());
    return TemplateStyle.MOTION_3D;
  }

  public static TemplateStyle currentStyle() {
    return currentStyle;
  }

  public static Palette currentPalette() {
    return forStyle(currentStyle);
  }

  public static Palette forStyle(TemplateStyle style) {
    TemplateStyle safe = style == null ? TemplateStyle.PAPER_CUTOUT : style;
    return switch (safe) {
      case PAPER_CUTOUT ->
          new Palette(
              false,
              new Color(232, 239, 230),
              new Color(245, 247, 239),
              new Color(223, 233, 222),
              new Color(24, 134, 107),
              new Color(213, 139, 101),
              new Color(212, 224, 211),
              new Color(34, 55, 46, 26),
              new Color(29, 44, 40),
              new Color(116, 129, 123),
              18,
              14,
              1,
              false);
      case MOTION_3D ->
          new Palette(
              true,
              new Color(25, 24, 36),
              new Color(36, 35, 49),
              new Color(32, 31, 45),
              new Color(182, 162, 245),
              new Color(240, 164, 141),
              new Color(57, 55, 72),
              new Color(0, 0, 0, 72),
              new Color(241, 239, 248),
              new Color(167, 164, 185),
              18,
              14,
              1,
              false);
      case VECTOR ->
          new Palette(
              false,
              new Color(250, 250, 250), // crisp gallery off-white
              new Color(255, 255, 255), // pure white card
              new Color(244, 244, 246), // clean vector rail
              new Color(37, 99, 235), // electric cobalt
              new Color(255, 90, 95), // bold coral
              new Color(28, 28, 32), // crisp ink outline
              new Color(20, 20, 24, 190), // hard offset shadow
              new Color(20, 20, 24), // jet ink
              new Color(88, 92, 102), // neutral slate
              8,
              8,
              2,
              true);
      case CLAYMATION ->
          new Palette(
              false,
              new Color(242, 238, 249), // soft pastel studio canvas
              new Color(252, 250, 255), // plump clay pod surface
              new Color(235, 229, 247), // soft clay sidebar
              new Color(130, 112, 242), // clay lavender accent
              new Color(255, 149, 112), // warm peach secondary
              new Color(223, 214, 242), // gentle clay edge
              new Color(108, 92, 186, 34), // warm pastel ambient shadow
              new Color(45, 37, 71), // plum ink
              new Color(112, 102, 140), // soft lilac muted
              24,
              20,
              1,
              false);
    };
  }

  public static void applyToFlatLaf(TemplateStyle style) {
    TemplateStyle safe = style == null ? TemplateStyle.PAPER_CUTOUT : style;
    currentStyle = safe;
    Palette p = forStyle(safe);
    if (p.dark()) {
      FlatDarkLaf.setup();
    } else {
      FlatLightLaf.setup();
    }

    String fontFamily =
        java.util.Arrays.asList(
                    java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                        .getAvailableFontFamilyNames(Locale.ROOT))
                .contains("Inter")
            ? "Inter"
            : "Dialog";
    UIManager.put("defaultFont", new Font(fontFamily, Font.PLAIN, 13));
    UIManager.put("Button.arc", p.controlArc());
    UIManager.put("Component.arc", p.controlArc());
    UIManager.put("TextComponent.arc", p.controlArc());
    UIManager.put("ProgressBar.arc", p.controlArc());
    UIManager.put("TabbedPane.tabArc", p.controlArc());
    UIManager.put("ScrollBar.thumbArc", 999);
    UIManager.put("Table.selectionArc", Math.min(12, p.controlArc()));
    UIManager.put("Component.focusWidth", 1);
    UIManager.put("Component.innerFocusWidth", 0);
    UIManager.put("Panel.background", p.surface());
    UIManager.put("Viewport.background", p.surface());
    Color inputSurface = p.dark() ? p.canvas() : p.surface();
    UIManager.put("TextField.background", inputSurface);
    UIManager.put("TextArea.background", inputSurface);
    UIManager.put("FormattedTextField.background", inputSurface);
    UIManager.put("PasswordField.background", inputSurface);
    UIManager.put("ComboBox.background", inputSurface);
    UIManager.put("TextField.disabledBackground", inputSurface);
    UIManager.put("TextArea.disabledBackground", inputSurface);
    UIManager.put("FormattedTextField.disabledBackground", inputSurface);
    UIManager.put("PasswordField.disabledBackground", inputSurface);
    UIManager.put("ComboBox.disabledBackground", inputSurface);
    UIManager.put("ComboBox.buttonBackground", p.sidebar());
    UIManager.put("ComboBox.buttonArrowColor", p.muted());
    UIManager.put("Spinner.background", inputSurface);
    UIManager.put("List.background", inputSurface);
    UIManager.put("TextField.foreground", p.text());
    UIManager.put("TextArea.foreground", p.text());
    UIManager.put("FormattedTextField.foreground", p.text());
    UIManager.put("PasswordField.foreground", p.text());
    UIManager.put("ComboBox.foreground", p.text());
    UIManager.put("Spinner.foreground", p.text());
    UIManager.put("List.foreground", p.text());
    UIManager.put("TextField.disabledForeground", p.muted());
    UIManager.put("TextArea.disabledForeground", p.muted());
    UIManager.put("FormattedTextField.disabledForeground", p.muted());
    UIManager.put("PasswordField.disabledForeground", p.muted());
    UIManager.put("ComboBox.disabledForeground", p.muted());
    UIManager.put("TextComponent.selectionBackground", p.accent());
    UIManager.put("TextComponent.selectionForeground", p.dark() ? p.canvas() : Color.WHITE);
    UIManager.put("TextField.caretForeground", p.accent());
    UIManager.put("TextArea.caretForeground", p.accent());
    UIManager.put("Component.borderColor", p.border());
    UIManager.put("TextField.borderColor", p.border());
    UIManager.put("TextArea.borderColor", p.border());
    UIManager.put("FormattedTextField.borderColor", p.border());
    UIManager.put("PasswordField.borderColor", p.border());
    UIManager.put("ComboBox.borderColor", p.border());
    UIManager.put("Spinner.borderColor", p.border());
    UIManager.put("List.selectionBackground", p.accent());
    UIManager.put("List.selectionForeground", p.dark() ? p.canvas() : Color.WHITE);
    UIManager.put("Component.focusColor", p.accent());
    UIManager.put("Button.hoverBorderColor", p.accent());
    UIManager.put("Button.hoverBackground", p.surface());
    UIManager.put("Button.focusedBorderColor", p.accent());
    UIManager.put("Label.disabledForeground", p.muted());
    UIManager.put("Button.margin", new Insets(6, 12, 6, 12));
    UIManager.put("Table.showHorizontalLines", false);
    UIManager.put("Table.showVerticalLines", false);
  }

  public static Border cardBorder(TemplateStyle style) {
    return cardBorder(style, false, 16, 16, 16, 16);
  }

  public static Border cardBorder(TemplateStyle style, boolean selected) {
    return cardBorder(style, selected, 14, 14, 14, 14);
  }

  public static Border cardBorder(
      TemplateStyle style, boolean selected, int top, int left, int bottom, int right) {
    Palette p = forStyle(style);
    Color stroke = selected ? p.accent() : p.border();
    int thickness = selected ? Math.max(2, p.borderThickness()) : p.borderThickness();
    return BorderFactory.createCompoundBorder(
        new RoundedCardBorder(stroke, p.shadow(), p.cardRadius(), thickness, p.hardOffsetShadow()),
        BorderFactory.createEmptyBorder(top, left, bottom, right));
  }

  public static Border scrollPaneBorder(TemplateStyle style) {
    Palette p = forStyle(style);
    return new RoundedCardBorder(
        p.border(), p.shadow(), Math.min(16, p.cardRadius()), p.borderThickness(), false);
  }

  public static Border sectionBorder(TemplateStyle style, String title) {
    Palette p = forStyle(style);
    return BorderFactory.createCompoundBorder(
        BorderFactory.createCompoundBorder(
            new RoundedCardBorder(
                p.border(), p.shadow(), p.cardRadius(), p.borderThickness(), p.hardOffsetShadow()),
            BorderFactory.createEmptyBorder(10, 12, 12, 12)),
        BorderFactory.createTitledBorder(BorderFactory.createEmptyBorder(0, 8, 0, 0), title));
  }

  public record Palette(
      boolean dark,
      Color canvas,
      Color surface,
      Color sidebar,
      Color accent,
      Color secondaryAccent,
      Color border,
      Color shadow,
      Color text,
      Color muted,
      int cardRadius,
      int controlArc,
      int borderThickness,
      boolean hardOffsetShadow) {}

  /**
   * Anti-aliased rounded border with subtle soft shadow or crisp offset shadow for Vector style.
   */
  public static final class RoundedCardBorder extends AbstractBorder {
    private final Color borderColor;
    private final Color shadowColor;
    private final int radius;
    private final int thickness;
    private final boolean hardOffset;

    public RoundedCardBorder(
        Color borderColor, Color shadowColor, int radius, int thickness, boolean hardOffset) {
      this.borderColor = borderColor == null ? Color.LIGHT_GRAY : borderColor;
      this.shadowColor = shadowColor == null ? new Color(0, 0, 0, 20) : shadowColor;
      this.radius = Math.max(4, radius);
      this.thickness = Math.max(1, thickness);
      this.hardOffset = hardOffset;
    }

    @Override
    public Insets getBorderInsets(Component c) {
      int pad = thickness + (hardOffset ? 3 : 2);
      return new Insets(thickness + 1, thickness + 1, pad + 1, pad);
    }

    @Override
    public Insets getBorderInsets(Component c, Insets insets) {
      Insets base = getBorderInsets(c);
      insets.set(base.top, base.left, base.bottom, base.right);
      return insets;
    }

    @Override
    public void paintBorder(Component c, Graphics graphics, int x, int y, int width, int height) {
      Graphics2D g = (Graphics2D) graphics.create();
      try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int shadowShift = hardOffset ? 3 : 2;
        double w = Math.max(1, width - shadowShift - thickness);
        double h = Math.max(1, height - shadowShift - thickness);
        double ox = x + thickness / 2.0;
        double oy = y + thickness / 2.0;

        // Shadow silhouette
        g.setColor(shadowColor);
        g.setStroke(new BasicStroke(hardOffset ? 2.0f : 1.5f));
        g.draw(
            new RoundRectangle2D.Double(ox + shadowShift, oy + shadowShift, w, h, radius, radius));

        // Main anti-aliased rounded border
        g.setColor(borderColor);
        g.setStroke(new BasicStroke(thickness));
        g.draw(new RoundRectangle2D.Double(ox, oy, w, h, radius, radius));
      } finally {
        g.dispose();
      }
    }
  }
}
