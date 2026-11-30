package com.skilltrack.model;

/** Shared user-customizable image slots applied across all 4 style templates. */
public enum TemplateImageSlot {
  HERO_BANNER(1280, 480, false),
  PROFILE_AVATAR(320, 320, true),
  CARD_TEXTURE(640, 640, true);

  private final int maxWidth;
  private final int maxHeight;
  private final boolean preserveAlpha;

  TemplateImageSlot(int maxWidth, int maxHeight, boolean preserveAlpha) {
    this.maxWidth = maxWidth;
    this.maxHeight = maxHeight;
    this.preserveAlpha = preserveAlpha;
  }

  public int maxWidth() {
    return maxWidth;
  }

  public int maxHeight() {
    return maxHeight;
  }

  public boolean preserveAlpha() {
    return preserveAlpha;
  }
}
