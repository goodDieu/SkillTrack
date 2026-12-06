package com.skilltrack.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;

/** Decodes, center-crops, and renders anti-aliased circular profile avatars across Swing views. */
final class AvatarHelper {
  private AvatarHelper() {}

  static BufferedImage decodeSquareAvatar(byte[] bytes) {
    if (bytes == null || bytes.length == 0) return null;
    try {
      BufferedImage source = ImageIO.read(new ByteArrayInputStream(bytes));
      if (source == null || source.getWidth() <= 0 || source.getHeight() <= 0) return null;
      int side = Math.min(source.getWidth(), source.getHeight());
      int offsetX = (source.getWidth() - side) / 2;
      int offsetY = (source.getHeight() - side) / 2;
      BufferedImage square = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = square.createGraphics();
      try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(
            source, 0, 0, side, side, offsetX, offsetY, offsetX + side, offsetY + side, null);
      } finally {
        g.dispose();
      }
      return square;
    } catch (Exception ignored) {
      return null;
    }
  }

  static ImageIcon createCircularIcon(
      BufferedImage squareAvatar, String initials, Color accent, int size) {
    int safeSize = Math.max(16, size);
    BufferedImage output = new BufferedImage(safeSize, safeSize, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = output.createGraphics();
    try {
      paintCircularAvatar(g, squareAvatar, initials, accent, 0, 0, safeSize);
    } finally {
      g.dispose();
    }
    return new ImageIcon(output);
  }

  static void paintCircularAvatar(
      Graphics2D graphics,
      BufferedImage squareAvatar,
      String initials,
      Color accent,
      int x,
      int y,
      int diameter) {
    Graphics2D g = (Graphics2D) graphics.create();
    try {
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(
          RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
      g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      Ellipse2D.Double circle = new Ellipse2D.Double(x, y, diameter, diameter);
      g.setClip(circle);
      if (squareAvatar != null) {
        g.drawImage(squareAvatar, x, y, diameter, diameter, null);
      } else {
        Color tone = accent == null ? DesignTokens.accent() : accent;
        g.setColor(DesignTokens.badgeBackground(tone));
        g.fill(circle);
        String text = (initials == null || initials.isBlank()) ? "?" : initials;
        g.setColor(tone);
        g.setFont(
            DesignTokens.bodyStrongFont().deriveFont(Math.max(11f, Math.round(diameter * 0.36f))));
        FontMetrics fm = g.getFontMetrics();
        int tx = x + (diameter - fm.stringWidth(text)) / 2;
        int ty = y + (diameter - fm.getHeight()) / 2 + fm.getAscent();
        g.drawString(text, tx, ty);
      }
      g.setClip(null);
      g.setColor(DesignTokens.border());
      g.setStroke(new BasicStroke(1f));
      g.draw(new Ellipse2D.Double(x + 0.5, y + 0.5, diameter - 1.0, diameter - 1.0));
    } finally {
      g.dispose();
    }
  }
}
