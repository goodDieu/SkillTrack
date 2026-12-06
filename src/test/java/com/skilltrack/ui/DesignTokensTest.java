package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.model.TemplateStyle;
import java.awt.Color;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class DesignTokensTest {
  private final TemplateStyle previous = AppThemePalette.currentStyle();

  @AfterEach
  void restoreTheme() {
    AppThemePalette.applyToFlatLaf(previous);
  }

  @Test
  void everyThemeMeetsWcagAaForTextMutedTextAndAccent() {
    for (TemplateStyle style : TemplateStyle.values()) {
      AppThemePalette.Palette p = AppThemePalette.forStyle(style);
      for (Color background : new Color[] {p.surface(), p.canvas(), p.sidebar()}) {
        assertThat(DesignTokens.contrastRatio(p.text(), background))
            .as("%s text", style)
            .isGreaterThanOrEqualTo(7.0);
        assertThat(DesignTokens.contrastRatio(p.muted(), background))
            .as("%s muted text", style)
            .isGreaterThanOrEqualTo(4.5);
        assertThat(DesignTokens.contrastRatio(p.accent(), background))
            .as("%s accent", style)
            .isGreaterThanOrEqualTo(4.5);
      }
      assertThat(DesignTokens.contrastRatio(p.onAccent(), p.accent()))
          .as("%s text on accent", style)
          .isGreaterThanOrEqualTo(4.5);
      for (Color status : new Color[] {p.success(), p.warning(), p.danger()}) {
        assertThat(DesignTokens.contrastRatio(status, p.surface()))
            .as("%s status color", style)
            .isGreaterThanOrEqualTo(4.5);
        assertThat(DesignTokens.contrastRatio(status, DesignTokens.mix(p.surface(), status, 0.2)))
            .as("%s status color on its badge", style)
            .isGreaterThanOrEqualTo(3.0);
      }
    }
  }

  @Test
  void spacingFollowsTheEightPixelGrid() {
    int[] steps = {
      DesignTokens.SPACE_S, DesignTokens.SPACE_M, DesignTokens.SPACE_L, DesignTokens.SPACE_XL
    };
    for (int step : steps) assertThat(step % 8).isZero();
    assertThat(DesignTokens.RADIUS).isEqualTo(8);
    assertThat(DesignTokens.SIZE_PAGE_TITLE)
        .isGreaterThan(DesignTokens.SIZE_SECTION_TITLE)
        .isGreaterThan(DesignTokens.SIZE_BODY);
    assertThat(DesignTokens.SIZE_BODY).isGreaterThan(DesignTokens.SIZE_CAPTION);
  }

  @Test
  void chartColorsAreLimitedToThreeQuietTones() {
    AppThemePalette.applyToFlatLaf(TemplateStyle.PAPER_CUTOUT);
    Color[] colors = DesignTokens.chartColors();
    assertThat(colors).hasSize(3);
    assertThat(colors[0]).isEqualTo(DesignTokens.accent());
  }

  @Test
  void mixClampsRatioAndBlendsChannels() {
    assertThat(DesignTokens.mix(Color.BLACK, Color.WHITE, 0.5)).isEqualTo(new Color(128, 128, 128));
    assertThat(DesignTokens.mix(Color.BLACK, Color.WHITE, 2.0)).isEqualTo(Color.WHITE);
  }
}
