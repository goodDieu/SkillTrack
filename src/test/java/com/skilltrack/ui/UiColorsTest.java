package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import org.junit.jupiter.api.Test;

class UiColorsTest {
  @Test
  void authAccentTextMeetsWcagAaContrastInBothThemes() {
    Color lightSurface = new Color(242, 242, 242);
    Color darkSurface = new Color(59, 62, 64);

    assertThat(UiColors.contrastRatio(UiColors.accentText(false), lightSurface))
        .isGreaterThanOrEqualTo(4.5);
    assertThat(UiColors.contrastRatio(UiColors.accentText(true), darkSurface))
        .isGreaterThanOrEqualTo(4.5);
    assertThat(UiColors.contrastRatio(Color.WHITE, UiColors.ACCENT)).isGreaterThanOrEqualTo(4.5);
  }
}
