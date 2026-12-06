package com.skilltrack.service;

import com.skilltrack.dao.TemplateDao;
import com.skilltrack.model.TemplateAsset;
import com.skilltrack.model.TemplateConfig;
import com.skilltrack.model.TemplateImageSlot;
import com.skilltrack.util.ValidationException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Map;

/** Template Studio configuration and encrypted image assets of the active profile. */
public final class TemplateStudioService {
  public static final int MAX_HEADLINE_LENGTH = 120;
  public static final int MAX_TAGLINE_LENGTH = 260;

  private final TemplateDao templateDao;
  private final ImageAssetSanitizer sanitizer;

  public TemplateStudioService(TemplateDao templateDao) {
    this(templateDao, new ImageAssetSanitizer());
  }

  TemplateStudioService(TemplateDao templateDao, ImageAssetSanitizer sanitizer) {
    this.templateDao = templateDao;
    this.sanitizer = sanitizer;
  }

  public TemplateConfig loadConfig(long userId) {
    requireUserId(userId);
    return templateDao.findConfig(userId).orElseGet(() -> TemplateConfig.defaults(userId));
  }

  public TemplateConfig saveConfig(TemplateConfig config) {
    if (config == null) throw new ValidationException("validation.studio.config.required");
    requireUserId(config.userId());
    String headline = normalize(config.headline());
    String tagline = normalize(config.tagline());
    if (headline.length() > MAX_HEADLINE_LENGTH)
      throw new ValidationException("validation.studio.headline.max120");
    if (tagline.length() > MAX_TAGLINE_LENGTH)
      throw new ValidationException("validation.studio.tagline.max260");
    return templateDao.saveConfig(
        new TemplateConfig(
            config.userId(),
            config.style(),
            headline,
            tagline,
            config.motionEnabled(),
            config.showKpis(),
            config.showWeeklyChart(),
            config.showChallenges(),
            config.showObjectives(),
            config.showSkills(),
            config.showMethods(),
            LocalDateTime.now()));
  }

  public Map<TemplateImageSlot, TemplateAsset> loadAssets(long userId) {
    requireUserId(userId);
    return templateDao.findAssets(userId);
  }

  public TemplateAsset importImage(long userId, TemplateImageSlot slot, Path imageFile) {
    requireUserId(userId);
    ImageAssetSanitizer.SanitizedImage clean = sanitizer.sanitize(imageFile, slot);
    return templateDao.saveAsset(
        new TemplateAsset(userId, slot, clean.mimeType(), clean.bytes(), LocalDateTime.now()));
  }

  public boolean removeImage(long userId, TemplateImageSlot slot) {
    requireUserId(userId);
    if (slot == null) throw new ValidationException("validation.image.slot.required");
    return templateDao.deleteAsset(userId, slot);
  }

  private void requireUserId(long userId) {
    if (userId <= 0) throw new ValidationException("validation.profile.invalid");
  }

  private String normalize(String value) {
    return value == null ? "" : value.trim();
  }
}
