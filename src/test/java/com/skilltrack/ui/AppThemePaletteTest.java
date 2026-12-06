package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.model.TemplateStyle;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.prefs.Preferences;
import javax.swing.JPanel;
import javax.swing.UIManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class AppThemePaletteTest {
  private Preferences testNode;

  @AfterEach
  void tearDown() throws Exception {
    AppThemePalette.resetPreferences();
    if (testNode != null) {
      testNode.removeNode();
      testNode = null;
    }
  }

  @Test
  void eachStyleExposesDistinctPaletteAndExpectedCornerRadiusHierarchy() {
    Set<Color> accents = new HashSet<>();
    Set<Color> canvases = new HashSet<>();
    for (TemplateStyle style : EnumSet.allOf(TemplateStyle.class)) {
      AppThemePalette.Palette palette = AppThemePalette.forStyle(style);
      assertThat(palette.accent()).isNotNull();
      assertThat(palette.canvas()).isNotNull();
      assertThat(palette.surface()).isNotNull();
      assertThat(palette.sidebar()).isNotNull();
      accents.add(palette.accent());
      canvases.add(palette.canvas());
    }

    assertThat(accents).hasSize(TemplateStyle.values().length);
    assertThat(canvases).hasSize(TemplateStyle.values().length);
    assertThat(AppThemePalette.forStyle(TemplateStyle.MOTION_3D).dark()).isTrue();
    assertThat(AppThemePalette.forStyle(TemplateStyle.PAPER_CUTOUT).dark()).isFalse();
    assertThat(AppThemePalette.forStyle(TemplateStyle.PAPER_CUTOUT).accent())
        .isEqualTo(new Color(24, 134, 107));
    assertThat(AppThemePalette.forStyle(TemplateStyle.PAPER_CUTOUT).surface())
        .isEqualTo(new Color(245, 247, 239));
    assertThat(AppThemePalette.forStyle(TemplateStyle.MOTION_3D).canvas())
        .isEqualTo(new Color(25, 24, 36));
    assertThat(AppThemePalette.forStyle(TemplateStyle.MOTION_3D).accent())
        .isEqualTo(new Color(182, 162, 245));
    assertThat(AppThemePalette.forStyle(TemplateStyle.MOTION_3D).surface())
        .isEqualTo(new Color(36, 35, 49));
    assertThat(AppThemePalette.forStyle(TemplateStyle.VECTOR).hardOffsetShadow()).isTrue();

    int clayRadius = AppThemePalette.forStyle(TemplateStyle.CLAYMATION).cardRadius();
    int paperRadius = AppThemePalette.forStyle(TemplateStyle.PAPER_CUTOUT).cardRadius();
    int vectorRadius = AppThemePalette.forStyle(TemplateStyle.VECTOR).cardRadius();
    assertThat(clayRadius).isGreaterThan(paperRadius);
    assertThat(paperRadius).isGreaterThan(vectorRadius);
  }

  @Test
  void preferencesPersistStyleAndToggleLightDarkRemembersLastLightStyle() {
    testNode = Preferences.userRoot().node("skilltrack-test-" + UUID.randomUUID());
    AppThemePalette.usePreferencesForTesting(testNode);

    AppThemePalette.saveStylePreference(TemplateStyle.CLAYMATION);
    assertThat(AppThemePalette.loadSavedStyle()).isEqualTo(TemplateStyle.CLAYMATION);

    TemplateStyle darkTarget = AppThemePalette.toggleLightDark(TemplateStyle.CLAYMATION);
    assertThat(darkTarget).isEqualTo(TemplateStyle.MOTION_3D);
    AppThemePalette.saveStylePreference(darkTarget);
    assertThat(AppThemePalette.loadSavedStyle()).isEqualTo(TemplateStyle.MOTION_3D);

    TemplateStyle restoredLight = AppThemePalette.toggleLightDark(TemplateStyle.MOTION_3D);
    assertThat(restoredLight).isEqualTo(TemplateStyle.CLAYMATION);
  }

  @Test
  void roundedCardBorderPaintsVisiblePixelsForEveryStyle() {
    JPanel dummy = new JPanel();
    for (TemplateStyle style : TemplateStyle.values()) {
      BufferedImage canvas = new BufferedImage(120, 60, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = canvas.createGraphics();
      try {
        AppThemePalette.cardBorder(style, true).paintBorder(dummy, g, 0, 0, 120, 60);
      } finally {
        g.dispose();
      }
      boolean painted = false;
      for (int x = 0; x < 120 && !painted; x++) {
        for (int y = 0; y < 60 && !painted; y++) {
          painted = (canvas.getRGB(x, y) >>> 24) != 0;
        }
      }
      assertThat(painted).as("style %s border should paint visible stroke", style).isTrue();
    }
  }

  @Test
  void inputControlsUseTheSelectedPalette() {
    TemplateStyle previousStyle = AppThemePalette.currentStyle();
    try {
      for (TemplateStyle style : TemplateStyle.values()) {
        AppThemePalette.applyToFlatLaf(style);
        AppThemePalette.Palette palette = AppThemePalette.forStyle(style);
        Color inputSurface = palette.dark() ? palette.canvas() : palette.surface();
        assertThat(UIManager.getColor("TextField.background")).isEqualTo(inputSurface);
        assertThat(UIManager.getColor("TextArea.background")).isEqualTo(inputSurface);
        assertThat(UIManager.getColor("ComboBox.background")).isEqualTo(inputSurface);
        assertThat(UIManager.getColor("TextField.disabledBackground")).isEqualTo(inputSurface);
        assertThat(UIManager.getColor("TextField.foreground")).isEqualTo(palette.text());
        assertThat(UIManager.getColor("TextComponent.selectionBackground"))
            .isEqualTo(palette.accent());
      }
    } finally {
      AppThemePalette.applyToFlatLaf(previousStyle);
    }
  }
}
