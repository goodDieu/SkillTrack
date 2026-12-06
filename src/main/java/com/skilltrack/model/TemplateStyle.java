package com.skilltrack.model;

import java.util.Locale;

/** Visual style presets available in the SkillTrack Template Studio. */
public enum TemplateStyle {
  PAPER_CUTOUT("paper-cutout"),
  MOTION_3D("3d-motion"),
  VECTOR("vector"),
  CLAYMATION("claymation");

  private final String slug;

  TemplateStyle(String slug) {
    this.slug = slug;
  }

  public String slug() {
    return slug;
  }

  public static TemplateStyle fromStorage(String value) {
    if (value == null || value.isBlank()) return PAPER_CUTOUT;
    String normalized = value.trim();
    for (TemplateStyle style : values()) {
      if (style.name().equalsIgnoreCase(normalized)
          || style.slug.equalsIgnoreCase(normalized.toLowerCase(Locale.ROOT))) {
        return style;
      }
    }
    return PAPER_CUTOUT;
  }
}
