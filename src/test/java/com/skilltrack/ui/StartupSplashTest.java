package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.List;
import org.junit.jupiter.api.Test;

class StartupSplashTest {
  @Test
  void logoIsAvailableAsAnApplicationResource() {
    var logo = AppLogo.loadImage();

    assertThat(logo).isNotNull();
    assertThat(logo.getWidth(null)).isEqualTo(540);
    assertThat(logo.getHeight(null)).isEqualTo(469);
  }

  @Test
  void logoIconFitsItsSquareBoundsWithoutDistortion() {
    var icon = AppLogo.createIcon(40);

    assertThat(icon.getIconWidth()).isEqualTo(40);
    assertThat(icon.getIconHeight()).isEqualTo(40);
    BufferedImage image =
        new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
    icon.paintIcon(null, image.getGraphics(), 0, 0);
    assertThat(image.getRGB(0, 0) >>> 24).isEqualTo(0);
    assertThat(image.getRGB(20, 20) >>> 24).isGreaterThan(0);
  }

  @Test
  void windowIconSizesAreProvidedForLinuxWindowManagers() {
    List<Image> icons = AppLogo.createWindowIcons();

    assertThat(icons.stream().map(image -> image.getWidth(null)).toList())
        .containsExactly(16, 24, 32, 48, 64, 128, 256);
  }
}
