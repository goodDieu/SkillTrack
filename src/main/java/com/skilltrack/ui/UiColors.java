package com.skilltrack.ui;

import java.awt.Color;

final class UiColors {
  static final Color ACCENT = new Color(81, 72, 229);
  static final Color BRAND = new Color(27, 34, 51);

  private UiColors() {}

  static Color accentText(boolean darkTheme) {
    return darkTheme ? new Color(170, 164, 255) : new Color(82, 73, 230);
  }

  static double contrastRatio(Color foreground, Color background) {
    double foregroundLuminance = relativeLuminance(foreground);
    double backgroundLuminance = relativeLuminance(background);
    return (Math.max(foregroundLuminance, backgroundLuminance) + 0.05)
        / (Math.min(foregroundLuminance, backgroundLuminance) + 0.05);
  }

  private static double relativeLuminance(Color color) {
    double red = linearize(color.getRed() / 255.0);
    double green = linearize(color.getGreen() / 255.0);
    double blue = linearize(color.getBlue() / 255.0);
    return 0.2126 * red + 0.7152 * green + 0.0722 * blue;
  }

  private static double linearize(double channel) {
    return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
  }
}
