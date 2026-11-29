package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skilltrack.model.TemplateImageSlot;
import com.skilltrack.util.ValidationException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class ImageAssetSanitizerTest {
  @Test
  void scalesDownOversizedRasterImageAndReencodesCleanly() throws Exception {
    BufferedImage large = new BufferedImage(1600, 900, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = large.createGraphics();
    g.setColor(Color.BLUE);
    g.fillRect(0, 0, 1600, 900);
    g.dispose();
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    ImageIO.write(large, "png", out);

    ImageAssetSanitizer sanitizer = new ImageAssetSanitizer();
    var result = sanitizer.sanitize(out.toByteArray(), TemplateImageSlot.HERO_BANNER);

    assertThat(result.width()).isLessThanOrEqualTo(TemplateImageSlot.HERO_BANNER.maxWidth());
    assertThat(result.height()).isLessThanOrEqualTo(TemplateImageSlot.HERO_BANNER.maxHeight());
    assertThat(result.bytes().length).isLessThanOrEqualTo(ImageAssetSanitizer.MAX_ENCODED_BYTES);
    assertThat(result.mimeType()).isIn("image/jpeg", "image/png");
  }

  @Test
  void rejectsNonImageAndSvgPayloads() {
    ImageAssetSanitizer sanitizer = new ImageAssetSanitizer();
    byte[] svgPayload = "<svg onload=\"alert(1)\"></svg>".getBytes(StandardCharsets.UTF_8);

    assertThatThrownBy(() -> sanitizer.sanitize(svgPayload, TemplateImageSlot.PROFILE_AVATAR))
        .isInstanceOf(ValidationException.class);
    assertThatThrownBy(() -> sanitizer.sanitize(new byte[0], TemplateImageSlot.CARD_TEXTURE))
        .isInstanceOf(ValidationException.class);
  }
}
