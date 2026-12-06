package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.model.TemplateStyle;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;
import org.junit.jupiter.api.Test;

class DonutChartPanelTest {
  @Test
  void paintsRingAndLegendPixelsForPopulatedAndEmptyStatesAcrossAllStyles() {
    for (TemplateStyle style : TemplateStyle.values()) {
      AppThemePalette.applyToFlatLaf(style);
      DonutChartPanel panel = new DonutChartPanel();
      panel.setData(
          List.of(
              new DonutChartPanel.Slice("Todo", 3, new Color(100, 116, 139)),
              new DonutChartPanel.Slice("Doing", 2, AppThemePalette.forStyle(style).accent()),
              new DonutChartPanel.Slice("Done", 5, new Color(16, 185, 129))),
          "50 %",
          "completed");
      panel.setSize(320, 160);
      panel.doLayout();

      BufferedImage populated = new BufferedImage(320, 160, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = populated.createGraphics();
      try {
        panel.paint(g);
      } finally {
        g.dispose();
      }
      assertThat(countNonTransparentPixels(populated))
          .as("populated donut for style %s", style)
          .isGreaterThan(500);

      panel.setData(List.of(), "0 %", "empty");
      panel.doLayout();
      BufferedImage empty = new BufferedImage(320, 160, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g2 = empty.createGraphics();
      try {
        panel.paint(g2);
      } finally {
        g2.dispose();
      }
      assertThat(countNonTransparentPixels(empty))
          .as("empty donut for style %s", style)
          .isGreaterThan(200);
    }
  }

  private static int countNonTransparentPixels(BufferedImage img) {
    int count = 0;
    for (int x = 0; x < img.getWidth(); x++) {
      for (int y = 0; y < img.getHeight(); y++) {
        if ((img.getRGB(x, y) >>> 24) != 0) count++;
      }
    }
    return count;
  }
}
