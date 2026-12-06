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
import javax.swing.plaf.BorderUIResource;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.InsetsUIResource;
import javax.swing.plaf.UIResource;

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
              new Color(0x131416),
              new Color(0x1C1D20),
              new Color(0x17181A),
              new Color(0x75A0D4),
              new Color(0x0B1320),
              new Color(0x2E3034),
              new Color(0xE6E7E9),
              new Color(0x9C9FA6),
              new Color(0x7DB892),
              new Color(0xD2B06A),
              new Color(0xE38A82));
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
    extra.put("@componentBackground", hex(p.input()));
    extra.put("@buttonBackground", hex(p.surface()));
    extra.put("@menuBackground", hex(p.raised()));
    FlatLaf.setGlobalExtraDefaults(extra);
    if (p.dark()) {
      FlatDarkLaf.setup();
    } else {
      FlatLightLaf.setup();
    }

    UIManager.put("defaultFont", new Font(resolveFontFamily(), Font.PLAIN, DesignTokens.SIZE_BODY));
    int arc = DesignTokens.RADIUS;
    putResource("Button.arc", arc);
    putResource("Component.arc", arc);
    putResource("CheckBox.arc", 4);
    putResource("TextComponent.arc", arc);
    putResource("ScrollPane.TextComponent.arc", arc);
    putResource("ProgressBar.arc", arc);
    putResource("TabbedPane.tabArc", arc);
    putResource("ScrollBar.thumbArc", 999);
    putResource("ScrollBar.width", 10);
    putResource("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
    putResource("Table.selectionArc", arc);
    putResource("Component.focusWidth", 1);
    putResource("Component.innerFocusWidth", 0);
    putResource("Panel.background", p.surface());
    putResource("Viewport.background", p.surface());
    putResource("Label.foreground", p.text());
    putResource("Label.disabledForeground", p.muted());

    Color inputSurface = p.input();
    Color inputBorder = p.inputBorder();
    Color raised = p.raised();
    Color selection = p.selection();
    Color inactiveSelection = p.inactiveSelection();
    Color disabledInput = p.dark() ? DesignTokens.mix(p.surface(), p.canvas(), 0.5) : p.canvas();
    Color disabledText = DesignTokens.mix(p.muted(), p.surface(), p.dark() ? 0.3 : 0.2);
    for (String key :
        new String[] {
          "TextField",
          "TextArea",
          "FormattedTextField",
          "PasswordField",
          "ComboBox",
          "Spinner",
          "EditorPane",
          "TextPane"
        }) {
      putResource(key + ".background", inputSurface);
      putResource(key + ".foreground", p.text());
      putResource(key + ".disabledBackground", disabledInput);
      putResource(key + ".inactiveBackground", disabledInput);
      putResource(key + ".disabledForeground", disabledText);
      putResource(key + ".inactiveForeground", disabledText);
      putResource(key + ".borderColor", inputBorder);
    }
    putResource("ComboBox.editableBackground", inputSurface);
    putResource("ComboBox.focusedBackground", inputSurface);
    putResource("ComboBox.buttonBackground", inputSurface);
    putResource("ComboBox.buttonEditableBackground", inputSurface);
    putResource("ComboBox.buttonFocusedBackground", inputSurface);
    putResource("ComboBox.buttonArrowColor", p.muted());
    putResource("ComboBox.buttonHoverArrowColor", p.text());
    putResource("ComboBox.buttonDisabledArrowColor", disabledText);
    putResource("ComboBox.buttonSeparatorColor", inputSurface);
    putResource("ComboBox.buttonDisabledSeparatorColor", disabledInput);
    putResource("ComboBox.popupBackground", raised);
    putResource("ComboBox.selectionBackground", p.hoverOn(raised));
    putResource("ComboBox.selectionForeground", p.text());
    putResource("ComboBox.selectionInsets", new Insets(0, 4, 0, 4));
    putResource("ComboBox.selectionArc", 6);
    putResource("ComboBox.popupInsets", new Insets(4, 0, 4, 0));
    putResource("Spinner.buttonBackground", inputSurface);
    putResource("Spinner.buttonSeparatorColor", inputBorder);
    putResource("Spinner.buttonArrowColor", p.muted());
    putResource("Spinner.buttonHoverArrowColor", p.text());
    putResource("Spinner.buttonDisabledArrowColor", disabledText);
    putResource("Component.borderColor", inputBorder);
    putResource("Component.disabledBorderColor", p.border());
    putResource("Component.focusedBorderColor", p.accent());
    putResource("Component.focusColor", DesignTokens.withAlpha(p.accent(), p.dark() ? 70 : 90));
    putResource("Component.error.focusedBorderColor", p.danger());
    putResource("Component.error.borderColor", DesignTokens.mix(inputBorder, p.danger(), 0.6));
    putResource("TextComponent.selectionBackground", selection);
    putResource("TextComponent.selectionForeground", p.text());
    putResource("TextField.caretForeground", p.text());
    putResource("TextArea.caretForeground", p.text());
    putResource("TextField.placeholderForeground", p.muted());
    putResource("List.background", p.surface());
    putResource("List.foreground", p.text());
    putResource("List.disabledForeground", disabledText);
    putResource("List.selectionBackground", selection);
    putResource("List.selectionForeground", p.text());
    putResource("List.selectionInactiveBackground", inactiveSelection);
    putResource("List.selectionInactiveForeground", p.text());
    putResource("Table.background", p.surface());
    putResource("Table.foreground", p.text());
    putResource("Table.selectionBackground", selection);
    putResource("Table.selectionForeground", p.text());
    putResource("Table.selectionInactiveBackground", inactiveSelection);
    putResource("Table.selectionInactiveForeground", p.text());
    putResource("Table.focusCellBackground", selection);
    putResource("Table.focusCellForeground", p.text());
    // Same insets as Table.cellMargins: the focused cell must not shift its text.
    putResource(
        "Table.focusCellHighlightBorder",
        BorderFactory.createEmptyBorder(0, DesignTokens.SPACE_S, 0, DesignTokens.SPACE_S));
    putResource(
        "Table.focusSelectedCellHighlightBorder",
        BorderFactory.createEmptyBorder(0, DesignTokens.SPACE_S, 0, DesignTokens.SPACE_S));
    putResource("Table.gridColor", p.border());
    putResource("Table.showHorizontalLines", true);
    putResource("Table.showVerticalLines", false);
    putResource("Table.rowHeight", 36);
    putResource("Table.cellMargins", new Insets(0, DesignTokens.SPACE_S, 0, DesignTokens.SPACE_S));
    putResource(
        "TableHeader.cellMargins", new Insets(0, DesignTokens.SPACE_S, 0, DesignTokens.SPACE_S));
    putResource("TableHeader.background", p.surface());
    putResource("TableHeader.foreground", p.muted());
    putResource("TableHeader.hoverBackground", p.hoverOn(p.surface()));
    putResource("TableHeader.separatorColor", p.surface());
    putResource("TableHeader.bottomSeparatorColor", p.border());
    putResource("TableHeader.height", 32);
    putResource("Button.background", p.surface());
    putResource("Button.foreground", p.text());
    putResource("Button.disabledText", disabledText);
    putResource("Button.disabledBackground", p.surface());
    putResource("Button.borderColor", inputBorder);
    putResource("Button.disabledBorderColor", p.border());
    putResource("Button.hoverBorderColor", DesignTokens.mix(inputBorder, p.text(), 0.2));
    putResource("Button.hoverBackground", p.hoverOn(p.surface()));
    putResource("Button.pressedBackground", DesignTokens.mix(p.surface(), p.text(), 0.1));
    putResource("Button.focusedBorderColor", p.accent());
    putResource("Button.toolbar.hoverBackground", p.hoverOn(p.surface()));
    putResource("Button.toolbar.pressedBackground", DesignTokens.mix(p.surface(), p.text(), 0.1));
    putResource("Button.toolbar.selectedBackground", selection);
    putResource("Button.default.background", p.accent());
    putResource("Button.default.foreground", p.onAccent());
    putResource("Button.default.borderColor", p.accent());
    putResource("Button.default.hoverBorderColor", p.accent());
    putResource("Button.default.focusedBorderColor", p.text());
    putResource("Button.default.focusColor", DesignTokens.withAlpha(p.accent(), 90));
    putResource("Button.default.hoverBackground", primaryHover(p));
    putResource("Button.default.pressedBackground", primaryPressed(p));
    putResource("Button.default.focusedBackground", p.accent());
    putResource("Button.default.boldText", false);
    putResource("Button.margin", new Insets(6, 14, 6, 14));
    putResource("ToggleButton.margin", new Insets(6, 14, 6, 14));
    Insets fieldMargin = new Insets(6, 8, 6, 8);
    putResource("TextField.margin", fieldMargin);
    putResource("PasswordField.margin", fieldMargin);
    putResource("FormattedTextField.margin", fieldMargin);
    putResource("Spinner.editorBorderPainted", false);
    putResource("ComboBox.padding", new Insets(5, 8, 5, 8));
    putResource("Button.minimumHeight", DesignTokens.CONTROL_HEIGHT);
    putResource("ToggleButton.selectedBackground", selection);
    putResource("ToggleButton.selectedForeground", p.text());
    putResource("ToggleButton.background", p.surface());
    putResource("ToggleButton.hoverBackground", p.hoverOn(p.surface()));
    putResource("ToggleButton.disabledSelectedBackground", inactiveSelection);
    putResource("ProgressBar.foreground", p.accent());
    putResource(
        "ProgressBar.background", DesignTokens.mix(p.surface(), p.text(), p.dark() ? 0.1 : 0.08));
    putResource("ProgressBar.selectionForeground", p.text());
    putResource("ProgressBar.selectionBackground", p.text());
    putResource("Separator.foreground", p.border());
    putResource("PopupMenu.borderColor", p.raisedBorder());
    putResource("PopupMenu.background", raised);
    putResource("PopupMenuSeparator.foreground", p.raisedBorder());
    putResource("Popup.dropShadowColor", Color.BLACK);
    putResource("Popup.dropShadowOpacity", p.dark() ? 0.5 : 0.15);
    for (String key :
        new String[] {"MenuItem", "Menu", "CheckBoxMenuItem", "RadioButtonMenuItem"}) {
      putResource(key + ".background", raised);
      putResource(key + ".foreground", p.text());
      putResource(key + ".disabledForeground", disabledText);
      putResource(key + ".selectionBackground", p.hoverOn(raised));
      putResource(key + ".selectionForeground", p.text());
      putResource(key + ".acceleratorForeground", p.muted());
      putResource(key + ".acceleratorSelectionForeground", p.muted());
    }
    putResource("MenuItem.selectionArc", 6);
    putResource("MenuItem.selectionInsets", new Insets(0, 4, 0, 4));
    putResource("TabbedPane.foreground", p.muted());
    putResource("TabbedPane.selectedForeground", p.text());
    putResource("TabbedPane.underlineColor", p.accent());
    putResource("TabbedPane.inactiveUnderlineColor", p.border());
    putResource("TabbedPane.hoverColor", p.hoverOn(p.surface()));
    putResource("TabbedPane.focusColor", p.surface());
    putResource("TabbedPane.selectedBackground", p.surface());
    putResource("TabbedPane.contentAreaColor", p.border());
    putResource("TabbedPane.tabSeparatorColor", p.border());
    putResource("TabbedPane.tabHeight", 36);
    putResource("ToolTip.background", raised);
    putResource("ToolTip.foreground", p.text());
    putResource(
        "ToolTip.border",
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(p.raisedBorder()),
            BorderFactory.createEmptyBorder(4, 8, 4, 8)));
    putResource("OptionPane.background", p.surface());
    putResource("OptionPane.foreground", p.text());
    putResource("OptionPane.messageForeground", p.text());
    putResource("OptionPane.icon.foreground", p.dark() ? p.canvas() : Color.WHITE);
    putResource("OptionPane.icon.informationColor", p.accent());
    putResource("OptionPane.icon.questionColor", p.accent());
    putResource("OptionPane.icon.warningColor", p.warning());
    putResource("OptionPane.icon.errorColor", p.danger());
    putResource("Dialog.background", p.surface());
    putResource("Dialog.foreground", p.text());
    putResource("RootPane.background", p.surface());
    putResource("ScrollPane.background", p.surface());
    putResource("ScrollPane.borderColor", p.border());
    putResource("ScrollBar.track", DesignTokens.withAlpha(p.surface(), 0));
    putResource("ScrollBar.thumb", DesignTokens.mix(p.surface(), p.text(), p.dark() ? 0.2 : 0.18));
    putResource(
        "ScrollBar.hoverThumbColor",
        DesignTokens.mix(p.surface(), p.text(), p.dark() ? 0.32 : 0.3));
    putResource(
        "ScrollBar.pressedThumbColor",
        DesignTokens.mix(p.surface(), p.text(), p.dark() ? 0.4 : 0.38));
    putResource("ScrollBar.hoverTrackColor", DesignTokens.withAlpha(p.text(), 10));
    putResource("TitledBorder.titleColor", p.text());
    putResource("CheckBox.foreground", p.text());
    putResource("RadioButton.foreground", p.text());
    putResource("CheckBox.disabledText", disabledText);
    putResource("RadioButton.disabledText", disabledText);
    for (String key : new String[] {"CheckBox", "RadioButton"}) {
      putResource(key + ".icon.background", inputSurface);
      putResource(key + ".icon.borderColor", DesignTokens.mix(inputBorder, p.text(), 0.15));
      putResource(key + ".icon.hoverBorderColor", DesignTokens.mix(inputBorder, p.text(), 0.35));
      putResource(key + ".icon.focusedBorderColor", p.accent());
      putResource(key + ".icon.disabledBackground", disabledInput);
      putResource(key + ".icon.disabledBorderColor", p.border());
      putResource(key + ".icon.selectedBackground", p.accent());
      putResource(key + ".icon.selectedBorderColor", p.accent());
      putResource(key + ".icon.hoverSelectedBackground", primaryHover(p));
      putResource(key + ".icon.checkmarkColor", p.onAccent());
      putResource(key + ".icon.centerDiameter", 6);
    }
    putResource("RadioButton.icon.centerColor", p.onAccent());
    putResource("Slider.thumbColor", p.accent());
    putResource("Slider.trackValueColor", p.accent());
    putResource("Slider.trackColor", p.border());
    putResource("[style]Button.primary", primaryButtonStyle(p));
    putResource("[style]ToggleButton.primary", primaryButtonStyle(p));
    putResource(
        "[style]Button.danger",
        "foreground: " + hex(p.danger()) + "; hoverBorderColor: " + hex(p.danger()));
    installOptionPaneTexts();
  }

  /** Localized labels for the standard JOptionPane buttons, which Swing does not translate. */
  static void installOptionPaneTexts() {
    UIManager.put("OptionPane.yesButtonText", Messages.get("option.yes"));
    UIManager.put("OptionPane.noButtonText", Messages.get("option.no"));
    UIManager.put("OptionPane.okButtonText", Messages.get("option.ok"));
    UIManager.put("OptionPane.cancelButtonText", Messages.get("option.cancel"));
    UIManager.put("FileChooser.openButtonText", Messages.get("option.open"));
    UIManager.put("FileChooser.saveButtonText", Messages.get("option.save"));
    UIManager.put("FileChooser.cancelButtonText", Messages.get("option.cancel"));
  }

  private static Color primaryHover(Palette p) {
    return DesignTokens.mix(p.accent(), p.dark() ? p.text() : Color.BLACK, p.dark() ? 0.14 : 0.1);
  }

  private static Color primaryPressed(Palette p) {
    return DesignTokens.mix(p.accent(), p.dark() ? p.canvas() : Color.BLACK, 0.18);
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
        + hex(primaryHover(p))
        + "; pressedBackground: "
        + hex(primaryPressed(p))
        + "; disabledBackground: "
        + hex(DesignTokens.mix(p.surface(), p.accent(), 0.35))
        + "; disabledText: "
        + hex(DesignTokens.mix(p.onAccent(), p.surface(), 0.3));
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

  /**
   * Applies {@code style} while the application is running: installs the look and feel, updates
   * every window, including hidden cards and dialogs kept for later, and re-resolves the colors
   * that components took from {@link DesignTokens}.
   */
  public static void applyLive(TemplateStyle style) {
    applyToFlatLaf(style);
    ThemeColor.refreshAllWindows();
  }

  /**
   * Stores a look-and-feel default. Colors, borders and insets are wrapped as {@link UIResource}:
   * Swing only replaces a component property on {@code updateUI()} when the current value is a
   * {@code UIResource}, so a plain {@link Color} would stay on every existing component after a
   * theme switch (white fields and dark labels in the dark theme).
   */
  static void putResource(String key, Object value) {
    Object stored = value;
    if (value instanceof UIResource) {
      stored = value;
    } else if (value instanceof Color color) {
      stored = new ColorUIResource(color);
    } else if (value instanceof Border border) {
      stored = new BorderUIResource(border);
    } else if (value instanceof Insets insets) {
      stored = new InsetsUIResource(insets.top, insets.left, insets.bottom, insets.right);
    }
    UIManager.put(key, stored);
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
    Color stroke = strokeFor(style, selected);
    return BorderFactory.createCompoundBorder(
        new RoundedCardBorder(stroke, DesignTokens.RADIUS),
        BorderFactory.createEmptyBorder(top, left, bottom, right));
  }

  public static Border scrollPaneBorder(TemplateStyle style) {
    return new RoundedCardBorder(strokeFor(style, false), DesignTokens.RADIUS);
  }

  /**
   * Stroke of a card border. For the active style it is a {@link ThemeColor}, resolved at paint
   * time, so that borders created before a theme switch follow it.
   */
  private static Color strokeFor(TemplateStyle style, boolean selected) {
    TemplateStyle safe = style == null ? TemplateStyle.PAPER_CUTOUT : style;
    if (safe == currentStyle) {
      return ThemeColor.of(selected ? ThemeColor.Role.ACCENT : ThemeColor.Role.BORDER);
    }
    Palette p = forStyle(safe);
    return selected ? p.accent() : p.border();
  }

  public static Border sectionBorder(TemplateStyle style, String title) {
    int pad = DesignTokens.SPACE_M;
    return BorderFactory.createCompoundBorder(
        BorderFactory.createCompoundBorder(
            new RoundedCardBorder(strokeFor(style, false), DesignTokens.RADIUS),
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
      Color danger) {

    /**
     * Background of text fields, combo boxes and spinners. In dark themes inputs sit one step above
     * the card they are placed on, so that they never read as holes.
     */
    public Color input() {
      return dark ? DesignTokens.mix(surface, text, 0.035) : surface;
    }

    /** Border of input controls: slightly stronger than the card border in dark themes. */
    public Color inputBorder() {
      return dark ? DesignTokens.mix(border, text, 0.08) : border;
    }

    /** Elevated layer for popup menus, drop-down lists and tooltips. */
    public Color raised() {
      return dark ? DesignTokens.mix(surface, text, 0.06) : surface;
    }

    /** Border of elevated layers. */
    public Color raisedBorder() {
      return dark ? DesignTokens.mix(border, text, 0.1) : border;
    }

    /** Neutral hover tint on the given background. */
    public Color hoverOn(Color background) {
      return DesignTokens.mix(background, text, dark ? 0.07 : 0.05);
    }

    /** Accent tint used for selected rows, list items and navigation entries. */
    public Color selection() {
      return DesignTokens.mix(surface, accent, dark ? 0.22 : 0.14);
    }

    /** Selection tint once the owning component has lost the focus. */
    public Color inactiveSelection() {
      return DesignTokens.mix(surface, text, dark ? 0.09 : 0.06);
    }
  }

  /**
   * Solid edge border, like {@link BorderFactory#createMatteBorder(int, int, int, int, Color)},
   * whose color is resolved at paint time when it is a {@link ThemeColor}.
   */
  public static Border matte(int top, int left, int bottom, int right, Color color) {
    return new LiveMatteBorder(new Insets(top, left, bottom, right), color);
  }

  private static final class LiveMatteBorder extends AbstractBorder {
    private final Insets widths;
    private final Color color;

    LiveMatteBorder(Insets widths, Color color) {
      this.widths = widths;
      this.color = color == null ? Color.LIGHT_GRAY : color;
    }

    @Override
    public Insets getBorderInsets(Component c) {
      return new Insets(widths.top, widths.left, widths.bottom, widths.right);
    }

    @Override
    public Insets getBorderInsets(Component c, Insets insets) {
      insets.set(widths.top, widths.left, widths.bottom, widths.right);
      return insets;
    }

    @Override
    public void paintBorder(Component c, Graphics graphics, int x, int y, int width, int height) {
      Color previous = graphics.getColor();
      graphics.setColor(ThemeColor.live(color));
      graphics.fillRect(x, y, width, widths.top);
      graphics.fillRect(x, y + height - widths.bottom, width, widths.bottom);
      graphics.fillRect(x, y, widths.left, height);
      graphics.fillRect(x + width - widths.right, y, widths.right, height);
      graphics.setColor(previous);
    }
  }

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
        g.setColor(ThemeColor.live(borderColor));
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
