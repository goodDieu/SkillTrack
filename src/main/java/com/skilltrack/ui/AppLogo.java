package com.skilltrack.ui;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;

public final class AppLogo {
  private static final int[] WINDOW_ICON_SIZES = {16, 24, 32, 48, 64, 128, 256};

  private AppLogo() {}

  public static Image loadImage() {
    return loadImage("/logo.jpg");
  }

  private static Image loadImage(String resource) {
    try {
      return ImageIO.read(Objects.requireNonNull(AppLogo.class.getResource(resource)));
    } catch (IOException exception) {
      throw new IllegalStateException("Cannot load the SkillTrack logo", exception);
    }
  }

  public static List<Image> createWindowIcons() {
    Image source = loadImage("/logo.png");
    return java.util.Arrays.stream(WINDOW_ICON_SIZES)
        .mapToObj(size -> (Image) resize(source, size, size))
        .toList();
  }

  public static ImageIcon createIcon(int size) {
    Image source = loadImage();
    BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
    Graphics2D graphics = image.createGraphics();
    graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    graphics.setRenderingHint(
        RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    graphics.setClip(new Ellipse2D.Double(0, 0, size, size));
    double scale =
        Math.max(size / (double) source.getWidth(null), size / (double) source.getHeight(null));
    int width = (int) Math.ceil(source.getWidth(null) * scale);
    int height = (int) Math.ceil(source.getHeight(null) * scale);
    graphics.drawImage(source, (size - width) / 2, (size - height) / 2, width, height, null);
    graphics.setClip(null);
    graphics.setColor(new java.awt.Color(255, 253, 245, 220));
    graphics.setStroke(new java.awt.BasicStroke(Math.max(1f, size / 40f)));
    graphics.draw(new Ellipse2D.Double(0.5, 0.5, size - 1.0, size - 1.0));
    graphics.dispose();
    return new ImageIcon(image);
  }

  private static BufferedImage resize(Image source, int width, int height) {
    BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    Graphics2D graphics = image.createGraphics();
    graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    graphics.setRenderingHint(
        RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    graphics.drawImage(source, 0, 0, width, height, null);
    graphics.dispose();
    return image;
  }
}
