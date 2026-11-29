package com.skilltrack.model;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;

/** Sanitized, EXIF-stripped raster image stored as an encrypted SQLite BLOB for a template slot. */
public record TemplateAsset(
    long userId,
    TemplateImageSlot slot,
    String mimeType,
    byte[] imageData,
    LocalDateTime dateMaj) {

  public TemplateAsset {
    Objects.requireNonNull(slot, "slot");
    Objects.requireNonNull(mimeType, "mimeType");
    Objects.requireNonNull(imageData, "imageData");
    imageData = imageData.clone();
    if (dateMaj == null) dateMaj = LocalDateTime.now();
  }

  @Override
  public byte[] imageData() {
    return imageData.clone();
  }

  public String toDataUri() {
    return "data:" + mimeType + ";base64," + Base64.getEncoder().encodeToString(imageData);
  }

  @Override
  public boolean equals(Object other) {
    if (this == other) return true;
    if (!(other instanceof TemplateAsset that)) return false;
    return userId == that.userId
        && slot == that.slot
        && mimeType.equals(that.mimeType)
        && Arrays.equals(imageData, that.imageData)
        && dateMaj.equals(that.dateMaj);
  }

  @Override
  public int hashCode() {
    int result = Objects.hash(userId, slot, mimeType, dateMaj);
    return 31 * result + Arrays.hashCode(imageData);
  }
}
