package com.skilltrack.model;

import java.time.LocalDateTime;

/** Persisted per-user visual style and privacy section toggles for the Template Studio. */
public record TemplateConfig(
    long userId,
    TemplateStyle style,
    String headline,
    String tagline,
    boolean motionEnabled,
    boolean showKpis,
    boolean showWeeklyChart,
    boolean showChallenges,
    boolean showObjectives,
    boolean showSkills,
    boolean showMethods,
    LocalDateTime dateMaj) {

  public TemplateConfig {
    if (style == null) style = TemplateStyle.PAPER_CUTOUT;
    if (dateMaj == null) dateMaj = LocalDateTime.now();
  }

  public static TemplateConfig defaults(long userId) {
    return new TemplateConfig(
        userId,
        TemplateStyle.PAPER_CUTOUT,
        "",
        "",
        true,
        true,
        true,
        true,
        true,
        true,
        true,
        LocalDateTime.now());
  }
}
