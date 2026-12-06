package com.skilltrack.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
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
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.prefs.Preferences;
import javax.swing.BorderFactory;
import javax.swing.UIManager;
import javax.swing.border.AbstractBorder;
import javax.swing.border.Border;

/**
 * Theme engine. Every theme is a neutral palette with a single accent color; the four {@link
 * TemplateStyle} values are kept for storage compatibility and map to Light, Dark, Slate and Sand.
 * Spacing, radius and type sizes live in {@link DesignTokens}.
 */
public final class AppThemePalette {
  private static final String STYLE_KEY = "uiStyle";
  private static final String LAST_LIGHT_STYLE_KEY = "uiLastLightStyle";
  private static final String DARK_THEME_KEY = "darkTheme";
  private static volatile Preferences preferences = Preferences.userNodeForPackage(Main.class);
  private static volatile TemplateStyle currentStyle = TemplateStyle.PAPER_CUTOUT;

  private static final Color LIGHT_SUCCESS = new Color(0x3D7A55);
  private static final Color LIGHT_WARNING = new Color(0x8A6A1F);
  private static final Color LIGHT_DANGER = new Color(0xA2453F);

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
    boolean dark = preferences.getBoolean(DARK_THEME_KEY, false);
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
              new Color(0xF4F4F2),
              Color.WHITE,
              new Color(0xFAFAF9),
              new Color(0x2F5D8A),
              Color.WHITE,
              new Color(0xE3E3DF),
              new Color(0x1F1F1D),
              new Color(0x62625C),
              LIGHT_SUCCESS,
              LIGHT_WARNING,
              LIGHT_DANGER);
      case MOTION_3D ->
          new Palette(
              true,
              new Color(0x161618),
              new Color(0x1F1F22),
              new Color(0x1A1A1D),
              new Color(0x8DB3DB),
              new Color(0x10161C),
              new Color(0x333337),
              new Color(0xECECEC),
              new Color(0xA3A3AA),
              new Color(0x7FB894),
              new Color(0xD2B06A),
              new Color(0xE08A82));
      case VECTOR ->
          new Palette(
              false,
              new Color(0xF2F4F7),
              Color.WHITE,
              new Color(0xF8F9FB),
              new Color(0x3A55A0),
              Color.WHITE,
              new Color(0xDFE3E8),
              new Color(0x1B1F24),
              new Color(0x5A636E),
              LIGHT_SUCCESS,
              LIGHT_WARNING,
              LIGHT_DANGER);
      case CLAYMATION ->
          new Palette(
              false,
              new Color(0xF5F2EE),
              Color.WHITE,
              new Color(0xFAF8F5),
              new Color(0x75506A),
              Color.WHITE,
              new Color(0xE5DFD7),
              new Color(0x24201B),
              new Color(0x675E55),
              LIGHT_SUCCESS,
              LIGHT_WARNING,
              LIGHT_DANGER);
    };
  }

  public static void applyToFlatLaf(TemplateStyle style) {
    TemplateStyle safe = style == null ? TemplateStyle.PAPER_CUTOUT : style;
    currentStyle = safe;
    Palette p = forStyle(safe);

    Map<String, String> extra = new LinkedHashMap<>();
    extra.put("@accentColor", hex(p.accent()));
    extra.put("@background", hex(p.surface()));
    extra.put("@foreground", hex(p.text()));
    extra.put("@componentBackground", hex(p.dark() ? p.canvas() : p.surface()));
    extra.put("@buttonBackground", hex(p.surface()));
    extra.put("@menuBackground", hex(p.surface()));
    FlatLaf.setGlobalExtraDefaults(extra);
    if (p.dark()) {
      FlatDarkLaf.setup();
    } else {
      FlatLightLaf.setup();
    }

    UIManager.put("defaultFont", new Font(resolveFontFamily(), Font.PLAIN, DesignTokens.SIZE_BODY));
    int arc = DesignTokens.RADIUS;
    UIManager.put("Button.arc", arc);
    UIManager.put("Component.arc", arc);
    UIManager.put("CheckBox.arc", 4);
    UIManager.put("TextComponent.arc", arc);
    UIManager.put("ProgressBar.arc", arc);
    UIManager.put("TabbedPane.tabArc", arc);
    UIManager.put("ScrollBar.thumbArc", 999);
    UIManager.put("ScrollBar.width", 10);
    UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
    UIManager.put("ScrollBar.track", p.surface());
    UIManager.put("Table.selectionArc", arc);
    UIManager.put("Component.focusWidth", 1);
    UIManager.put("Component.innerFocusWidth", 0);
    UIManager.put("Panel.background", p.surface());
    UIManager.put("Viewport.background", p.surface());
    UIManager.put("Label.foreground", p.text());
    UIManager.put("Label.disabledForeground", p.muted());

    Color inputSurface = p.dark() ? p.canvas() : p.surface();
    for (String key :
        new String[] {
          "TextField",
          "TextArea",
          "FormattedTextField",
          "PasswordField",
          "ComboBox",
          "Spinner",
          "List",
          "EditorPane",
          "TextPane"
        }) {
      UIManager.put(key + ".background", inputSurface);
      UIManager.put(key + ".foreground", p.text());
      UIManager.put(key + ".disabledBackground", inputSurface);
      UIManager.put(key + ".inactiveBackground", inputSurface);
      UIManager.put(key + ".disabledForeground", p.muted());
      UIManager.put(key + ".borderColor", p.border());
    }
    UIManager.put("ComboBox.buttonBackground", inputSurface);
    UIManager.put("ComboBox.buttonEditableBackground", inputSurface);
    UIManager.put("ComboBox.buttonArrowColor", p.muted());
    UIManager.put("Component.borderColor", p.border());
    UIManager.put("Component.disabledBorderColor", p.border());
    UIManager.put("Component.focusedBorderColor", p.accent());
    UIManager.put("Component.focusColor", DesignTokens.withAlpha(p.accent(), 90));
    UIManager.put("TextComponent.selectionBackground", p.accent());
    UIManager.put("TextComponent.selectionForeground", p.onAccent());
    UIManager.put("TextField.caretForeground", p.text());
    UIManager.put("TextArea.caretForeground", p.text());
    UIManager.put("TextField.placeholderForeground", p.muted());
    UIManager.put("List.selectionBackground", DesignTokens.mix(p.surface(), p.accent(), 0.16));
    UIManager.put("List.selectionForeground", p.text());
    UIManager.put(
        "List.selectionInactiveBackground", DesignTokens.mix(p.surface(), p.text(), 0.06));
    UIManager.put("Table.background", p.surface());
    UIManager.put("Table.foreground", p.text());
    UIManager.put("Table.selectionBackground", DesignTokens.mix(p.surface(), p.accent(), 0.16));
    UIManager.put("Table.selectionForeground", p.text());
    UIManager.put(
        "Table.selectionInactiveBackground", DesignTokens.mix(p.surface(), p.text(), 0.06));
    UIManager.put("Table.selectionInactiveForeground", p.text());
    UIManager.put("Table.gridColor", p.border());
    UIManager.put("Table.showHorizontalLines", true);
    UIManager.put("Table.showVerticalLines", false);
    UIManager.put(
        "Table.cellMargins", new Insets(0, DesignTokens.SPACE_S, 0, DesignTokens.SPACE_S));
    UIManager.put("TableHeader.background", p.surface());
    UIManager.put("TableHeader.foreground", p.muted());
    UIManager.put("TableHeader.separatorColor", p.surface());
    UIManager.put("TableHeader.bottomSeparatorColor", p.border());
    UIManager.put("TableHeader.height", 32);
    UIManager.put("Button.background", p.surface());
    UIManager.put("Button.foreground", p.text());
    UIManager.put("Button.borderColor", p.border());
    UIManager.put("Button.hoverBorderColor", DesignTokens.mix(p.border(), p.text(), 0.25));
    UIManager.put("Button.hoverBackground", DesignTokens.mix(p.surface(), p.text(), 0.04));
    UIManager.put("Button.pressedBackground", DesignTokens.mix(p.surface(), p.text(), 0.08));
    UIManager.put("Button.focusedBorderColor", p.accent());
    UIManager.put("Button.toolbar.hoverBackground", DesignTokens.mix(p.surface(), p.text(), 0.06));
    UIManager.put("Button.toolbar.pressedBackground", DesignTokens.mix(p.surface(), p.text(), 0.1));
    UIManager.put(
        "Button.toolbar.selectedBackground", DesignTokens.mix(p.surface(), p.accent(), 0.14));
    UIManager.put("Button.default.background", p.accent());
    UIManager.put("Button.default.foreground", p.onAccent());
    UIManager.put("Button.default.borderColor", p.accent());
    UIManager.put("Button.default.hoverBackground", DesignTokens.mix(p.accent(), p.text(), 0.12));
    UIManager.put("Button.default.focusedBackground", p.accent());
    UIManager.put("Button.default.boldText", false);
    UIManager.put("Button.margin", new Insets(6, 14, 6, 14));
    UIManager.put("ToggleButton.margin", new Insets(6, 14, 6, 14));
    Insets fieldMargin = new Insets(6, 8, 6, 8);
    UIManager.put("TextField.margin", fieldMargin);
    UIManager.put("PasswordField.margin", fieldMargin);
    UIManager.put("FormattedTextField.margin", fieldMargin);
    UIManager.put("Spinner.editorBorderPainted", false);
    UIManager.put("ComboBox.padding", new Insets(5, 8, 5, 8));
    UIManager.put("Button.minimumHeight", DesignTokens.CONTROL_HEIGHT);
    UIManager.put(
        "ToggleButton.selectedBackground", DesignTokens.mix(p.surface(), p.accent(), 0.14));
    UIManager.put("ToggleButton.selectedForeground", p.text());
    UIManager.put("ToggleButton.background", p.surface());
    UIManager.put("ProgressBar.foreground", p.accent());
    UIManager.put("ProgressBar.background", DesignTokens.mix(p.surface(), p.text(), 0.08));
    UIManager.put("ProgressBar.selectionForeground", p.text());
    UIManager.put("ProgressBar.selectionBackground", p.text());
    UIManager.put("Separator.foreground", p.border());
    UIManager.put("PopupMenu.borderColor", p.border());
    UIManager.put("PopupMenu.background", p.surface());
    UIManager.put("MenuItem.selectionBackground", DesignTokens.mix(p.surface(), p.text(), 0.06));
    UIManager.put("MenuItem.selectionForeground", p.text());
    UIManager.put("TabbedPane.underlineColor", p.accent());
    UIManager.put("TabbedPane.inactiveUnderlineColor", p.border());
    UIManager.put("TabbedPane.hoverColor", DesignTokens.mix(p.surface(), p.text(), 0.04));
    UIManager.put("TabbedPane.focusColor", p.surface());
    UIManager.put("TabbedPane.selectedBackground", p.surface());
    UIManager.put("TabbedPane.contentAreaColor", p.border());
    UIManager.put("TabbedPane.tabHeight", 36);
    UIManager.put("ToolTip.background", p.surface());
    UIManager.put("ToolTip.foreground", p.text());
    UIManager.put("ToolTip.border", BorderFactory.createLineBorder(p.border()));
    UIManager.put("OptionPane.background", p.surface());
    UIManager.put("ScrollPane.background", p.surface());
    UIManager.put("ScrollPane.borderColor", p.border());
    UIManager.put("TitledBorder.titleColor", p.text());
    UIManager.put("CheckBox.icon.selectedBackground", p.accent());
    UIManager.put("CheckBox.icon.checkmarkColor", p.onAccent());
    UIManager.put("CheckBox.icon.selectedBorderColor", p.accent());
    UIManager.put("Slider.thumbColor", p.accent());
    UIManager.put("Slider.trackValueColor", p.accent());
    UIManager.put("Slider.trackColor", p.border());
    UIManager.put("[style]Button.primary", primaryButtonStyle(p));
    UIManager.put("[style]ToggleButton.primary", primaryButtonStyle(p));
    UIManager.put(
        "[style]Button.danger",
        "foreground: " + hex(p.danger()) + "; hoverBorderColor: " + hex(p.danger()));
  }

  private static String primaryButtonStyle(Palette p) {
    return "background: "
        + hex(p.accent())
        + "; foreground: "
        + hex(p.onAccent())
        + "; borderColor: "
        + hex(p.accent())
        + "; hoverBorderColor: "
        + hex(p.accent())
        + "; focusedBorderColor: "
        + hex(p.text())
        + "; hoverBackground: "
        + hex(DesignTokens.mix(p.accent(), p.text(), 0.12))
        + "; pressedBackground: "
        + hex(DesignTokens.mix(p.accent(), p.text(), 0.2));
  }

  static String hex(Color color) {
    return String.format(
        Locale.ROOT, "#%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue());
  }

  private static String resolveFontFamily() {
    Font flatDefault = UIManager.getFont("defaultFont");
    String[] available =
        java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
            .getAvailableFontFamilyNames(Locale.ROOT);
    if (Arrays.asList(available).contains("Inter")) return "Inter";
    return flatDefault == null ? Font.DIALOG : flatDefault.getFamily();
  }

  /** Card border: 1 px neutral stroke, uniform radius, inner padding. */
  public static Border cardBorder(TemplateStyle style) {
    int pad = DesignTokens.SPACE_M;
    return cardBorder(style, false, pad, pad, pad, pad);
  }

  public static Border cardBorder(TemplateStyle style, boolean selected) {
    int pad = DesignTokens.SPACE_M;
    return cardBorder(style, selected, pad, pad, pad, pad);
  }

  public static Border cardBorder(
      TemplateStyle style, boolean selected, int top, int left, int bottom, int right) {
    Palette p = forStyle(style);
    Color stroke = selected ? p.accent() : p.border();
    return BorderFactory.createCompoundBorder(
        new RoundedCardBorder(stroke, DesignTokens.RADIUS),
        BorderFactory.createEmptyBorder(top, left, bottom, right));
  }

  public static Border scrollPaneBorder(TemplateStyle style) {
    return new RoundedCardBorder(forStyle(style).border(), DesignTokens.RADIUS);
  }

  public static Border sectionBorder(TemplateStyle style, String title) {
    Palette p = forStyle(style);
    int pad = DesignTokens.SPACE_M;
    return BorderFactory.createCompoundBorder(
        BorderFactory.createCompoundBorder(
            new RoundedCardBorder(p.border(), DesignTokens.RADIUS),
            BorderFactory.createEmptyBorder(pad - 4, pad, pad, pad)),
        BorderFactory.createTitledBorder(BorderFactory.createEmptyBorder(), title));
  }

  /**
   * Neutral palette with exactly one accent. Status colors are desaturated and reserved for state
   * information.
   */
  public record Palette(
      boolean dark,
      Color canvas,
      Color surface,
      Color sidebar,
      Color accent,
      Color onAccent,
      Color border,
      Color text,
      Color muted,
      Color success,
      Color warning,
      Color danger) {}

  /**
   * Anti-aliased 1 px rounded border. The corners outside the radius are painted with the
   * background of the nearest opaque ancestor so that opaque panels look rounded.
   */
  public static final class RoundedCardBorder extends AbstractBorder {
    private final Color borderColor;
    private final int radius;

    public RoundedCardBorder(Color borderColor, int radius) {
      this.borderColor = borderColor == null ? Color.LIGHT_GRAY : borderColor;
      this.radius = Math.max(2, radius);
    }

    @Override
    public Insets getBorderInsets(Component c) {
      return new Insets(1, 1, 1, 1);
    }

    @Override
    public Insets getBorderInsets(Component c, Insets insets) {
      insets.set(1, 1, 1, 1);
      return insets;
    }

    @Override
    public void paintBorder(Component c, Graphics graphics, int x, int y, int width, int height) {
      Graphics2D g = (Graphics2D) graphics.create();
      try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        RoundRectangle2D shape =
            new RoundRectangle2D.Double(
                x + 0.5, y + 0.5, width - 1.0, height - 1.0, radius * 2.0, radius * 2.0);
        if (c != null && c.isOpaque()) {
          Color outside = opaqueAncestorBackground(c);
          if (outside != null) {
            Area corners = new Area(new Rectangle2D.Double(x, y, width, height));
            corners.subtract(new Area(shape));
            g.setColor(outside);
            g.fill(corners);
          }
        }
        g.setColor(borderColor);
        g.setStroke(new BasicStroke(1f));
        g.draw(shape);
      } finally {
        g.dispose();
      }
    }

    private static Color opaqueAncestorBackground(Component c) {
      Component parent = c.getParent();
      while (parent != null) {
        if (parent.isOpaque() && parent.getBackground() != null) return parent.getBackground();
        parent = parent.getParent();
      }
      return null;
    }
  }
}
