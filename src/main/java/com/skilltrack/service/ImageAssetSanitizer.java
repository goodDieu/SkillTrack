package com.skilltrack.service;

import com.skilltrack.model.TemplateImageSlot;
import com.skilltrack.util.ValidationException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/**
 * Validates, resizes, and re-encodes user-selected raster images into clean EXIF-stripped PNG or
 * JPEG payloads bounded for encrypted SQLite BLOB storage.
 */
public final class ImageAssetSanitizer {
  public static final long MAX_RAW_INPUT_BYTES = 10L * 1024 * 1024;
  public static final int MAX_ENCODED_BYTES = 1024 * 1024;
  private static final long MAX_SOURCE_PIXELS = 12_000_000L;
  private static final int MAX_SOURCE_DIMENSION = 10_000;

  public SanitizedImage sanitize(Path sourcePath, TemplateImageSlot slot) {
    if (sourcePath == null) throw new ValidationException("Image file is required");
    if (slot == null) throw new ValidationException("Image slot is required");
    try {
      if (!Files.isRegularFile(sourcePath))
        throw new ValidationException("Selected image file does not exist");
      long size = Files.size(sourcePath);
      if (size <= 0 || size > MAX_RAW_INPUT_BYTES)
        throw new ValidationException("Image file must be between 1 byte and 10 MB");
      return sanitize(Files.readAllBytes(sourcePath), slot);
    } catch (IOException exception) {
      throw new ValidationException("Unable to read selected image: " + exception.getMessage());
    }
  }

  public SanitizedImage sanitize(byte[] rawBytes, TemplateImageSlot slot) {
    if (rawBytes == null || rawBytes.length == 0)
      throw new ValidationException("Image data is empty");
    if (rawBytes.length > MAX_RAW_INPUT_BYTES)
      throw new ValidationException("Image file must not exceed 10 MB");
    if (slot == null) throw new ValidationException("Image slot is required");

    BufferedImage source = decodeWithinBounds(rawBytes);
    int width = source.getWidth();
    int height = source.getHeight();

    BufferedImage scaled =
        scaleDown(source, slot.maxWidth(), slot.maxHeight(), slot.preserveAlpha());
    try {
      if (slot.preserveAlpha()) {
        byte[] png = encodePng(scaled);
        if (png.length <= MAX_ENCODED_BYTES) {
          return new SanitizedImage("image/png", png, scaled.getWidth(), scaled.getHeight());
        }
      }
      BufferedImage rgb = flattenToRgb(scaled);
      float quality = 0.86f;
      while (quality >= 0.45f) {
        byte[] jpeg = encodeJpeg(rgb, quality);
        if (jpeg.length <= MAX_ENCODED_BYTES) {
          return new SanitizedImage("image/jpeg", jpeg, rgb.getWidth(), rgb.getHeight());
        }
        quality -= 0.12f;
      }
      throw new ValidationException("Encoded image still exceeds the 1 MB storage limit");
    } catch (IOException exception) {
      throw new ValidationException("Unable to re-encode image");
    }
  }

  private BufferedImage decodeWithinBounds(byte[] rawBytes) {
    try (ImageInputStream input =
        ImageIO.createImageInputStream(new ByteArrayInputStream(rawBytes))) {
      if (input == null) {
        throw new ValidationException("Unsupported image format (use PNG, JPG, or GIF)");
      }
      Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
      if (!readers.hasNext()) {
        throw new ValidationException("Unsupported image format (use PNG, JPG, or GIF)");
      }
      ImageReader reader = readers.next();
      try {
        reader.setInput(input, true, true);
        int width = reader.getWidth(0);
        int height = reader.getHeight(0);
        if (width <= 0
            || height <= 0
            || width > MAX_SOURCE_DIMENSION
            || height > MAX_SOURCE_DIMENSION
            || (long) width * height > MAX_SOURCE_PIXELS) {
          throw new ValidationException("Image dimensions exceed supported pixel bounds");
        }
        BufferedImage decoded = reader.read(0);
        if (decoded == null) {
          throw new ValidationException("Unsupported image format (use PNG, JPG, or GIF)");
        }
        return decoded;
      } finally {
        reader.dispose();
      }
    } catch (IOException exception) {
      throw new ValidationException("Unable to decode image file");
    }
  }

  private BufferedImage scaleDown(
      BufferedImage source, int maxWidth, int maxHeight, boolean preserveAlpha) {
    int width = source.getWidth();
    int height = source.getHeight();
    double scale = Math.min(1.0, Math.min((double) maxWidth / width, (double) maxHeight / height));
    int targetWidth = Math.max(1, (int) Math.round(width * scale));
    int targetHeight = Math.max(1, (int) Math.round(height * scale));

    int imageType = preserveAlpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
    BufferedImage output = new BufferedImage(targetWidth, targetHeight, imageType);
    Graphics2D g = output.createGraphics();
    try {
      g.setRenderingHint(
          RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
      g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      if (!preserveAlpha) {
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, targetWidth, targetHeight);
      }
      g.drawImage(source, 0, 0, targetWidth, targetHeight, null);
    } finally {
      g.dispose();
    }
    return output;
  }

  private BufferedImage flattenToRgb(BufferedImage source) {
    if (source.getType() == BufferedImage.TYPE_INT_RGB) return source;
    BufferedImage rgb =
        new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
    Graphics2D g = rgb.createGraphics();
    try {
      g.setColor(Color.WHITE);
      g.fillRect(0, 0, source.getWidth(), source.getHeight());
      g.drawImage(source, 0, 0, null);
    } finally {
      g.dispose();
    }
    return rgb;
  }

  private byte[] encodePng(BufferedImage image) throws IOException {
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    if (!ImageIO.write(image, "png", output)) throw new IOException("PNG encoder unavailable");
    return output.toByteArray();
  }

  private byte[] encodeJpeg(BufferedImage image, float quality) throws IOException {
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    var writers = ImageIO.getImageWritersByFormatName("jpeg");
    if (!writers.hasNext()) throw new IOException("JPEG encoder unavailable");
    ImageWriter writer = writers.next();
    try (MemoryCacheImageOutputStream stream = new MemoryCacheImageOutputStream(output)) {
      writer.setOutput(stream);
      ImageWriteParam params = writer.getDefaultWriteParam();
      if (params.canWriteCompressed()) {
        params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        params.setCompressionQuality(quality);
      }
      writer.write(null, new IIOImage(image, null, null), params);
    } finally {
      writer.dispose();
    }
    return output.toByteArray();
  }

  public record SanitizedImage(String mimeType, byte[] bytes, int width, int height) {}
}
