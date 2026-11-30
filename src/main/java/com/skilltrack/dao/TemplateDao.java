package com.skilltrack.dao;

import com.skilltrack.model.TemplateAsset;
import com.skilltrack.model.TemplateConfig;
import com.skilltrack.model.TemplateImageSlot;
import java.util.Map;
import java.util.Optional;

public interface TemplateDao {
  Optional<TemplateConfig> findConfig(long userId);

  TemplateConfig saveConfig(TemplateConfig config);

  Map<TemplateImageSlot, TemplateAsset> findAssets(long userId);

  TemplateAsset saveAsset(TemplateAsset asset);

  boolean deleteAsset(long userId, TemplateImageSlot slot);
}
