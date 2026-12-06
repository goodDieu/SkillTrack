package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import org.junit.jupiter.api.Test;

class AvatarHelperTest {
  @Test
  void decodeSquareAvatarCenterCropsRectangularImage() throws Exception {
    BufferedImage rect = new BufferedImage(120, 60, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = rect.createGraphics();
    try {
      g.setColor(Color.RED);
      g.fillRect(0, 0, 120, 60);
      g.setColor(Color.BLUE);
      g.fillRect(30, 0, 60, 60);
    } finally {
      g.dispose();
    }
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    ImageIO.write(rect, "png", out);

    BufferedImage cropped = AvatarHelper.decodeSquareAvatar(out.toByteArray());
    assertThat(cropped).isNotNull();
    assertThat(cropped.getWidth()).isEqualTo(60);
    assertThat(cropped.getHeight()).isEqualTo(60);
    assertThat(new Color(cropped.getRGB(30, 30))).isEqualTo(Color.BLUE);
  }

  @Test
  void decodeSquareAvatarReturnsNullForCorruptOrEmptyBytes() {
    assertThat(AvatarHelper.decodeSquareAvatar(null)).isNull();
    assertThat(AvatarHelper.decodeSquareAvatar(new byte[0])).isNull();
    assertThat(AvatarHelper.decodeSquareAvatar(new byte[] {1, 2, 3, 4, 5})).isNull();
  }

  @Test
  void createCircularIconPaintsImageAndInitialsFallbackWithTransparentCorners() {
    BufferedImage photo = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = photo.createGraphics();
    try {
      g.setColor(new Color(40, 160, 120));
      g.fillRect(0, 0, 64, 64);
    } finally {
      g.dispose();
    }

    ImageIcon fromPhoto = AvatarHelper.createCircularIcon(photo, "RG", Color.MAGENTA, 48);
    assertThat(fromPhoto.getIconWidth()).isEqualTo(48);
    assertThat(fromPhoto.getIconHeight()).isEqualTo(48);
    BufferedImage photoImg = (BufferedImage) fromPhoto.getImage();
    assertThat((photoImg.getRGB(0, 0) >>> 24)).isZero();
    assertThat((photoImg.getRGB(24, 24) >>> 24)).isGreaterThan(200);

    ImageIcon fallback = AvatarHelper.createCircularIcon(null, "RG", new Color(91, 79, 190), 48);
    BufferedImage fallbackImg = (BufferedImage) fallback.getImage();
    assertThat((fallbackImg.getRGB(0, 0) >>> 24)).isZero();
    assertThat((fallbackImg.getRGB(24, 24) >>> 24)).isGreaterThan(200);
  }
}
