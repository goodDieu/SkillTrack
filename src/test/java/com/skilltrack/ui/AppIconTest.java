package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

class AppIconTest {
  @Test
  void iconsPaintIntoTheirDeclaredBounds() {
    for (AppIcon.Name name : AppIcon.Name.values()) {
      AppIcon icon = new AppIcon(name, java.awt.Color.BLACK, 20);
      BufferedImage image =
          new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_ARGB);

      icon.paintIcon(null, image.getGraphics(), 0, 0);

      assertThat(icon.getIconWidth()).isEqualTo(20);
      assertThat(icon.getIconHeight()).isEqualTo(20);
      boolean hasPaintedPixel = false;
      for (int x = 0; x < icon.getIconWidth(); x++) {
        for (int y = 0; y < icon.getIconHeight(); y++) {
          hasPaintedPixel |= (image.getRGB(x, y) >>> 24) != 0;
        }
      }
      assertThat(hasPaintedPixel).isTrue();
    }
  }
}
