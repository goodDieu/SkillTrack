package com.skilltrack.service;

import com.skilltrack.dao.TemplateDao;
import com.skilltrack.model.Competence;
import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import com.skilltrack.model.Jalon;
import com.skilltrack.model.Methode;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.model.TemplateAsset;
import com.skilltrack.model.TemplateConfig;
import com.skilltrack.model.TemplateImageSlot;
import com.skilltrack.model.Utilisateur;
import com.skilltrack.util.ValidationException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Coordinates Template Studio configuration, encrypted image asset import/deletion, public-safe
 * showcase assembly, and offline HTML export.
 */
public final class TemplateStudioService {
  public static final int MAX_HEADLINE_LENGTH = 120;
  public static final int MAX_TAGLINE_LENGTH = 260;

  private final TemplateDao templateDao;
  private final DefiService defiService;
  private final ObjectifService objectifService;
  private final CompetenceService competenceService;
  private final MethodeService methodeService;
  private final ImageAssetSanitizer sanitizer;
  private final ShowcaseHtmlRenderer renderer;

  public TemplateStudioService(
      TemplateDao templateDao,
      DefiService defiService,
      ObjectifService objectifService,
      CompetenceService competenceService,
      MethodeService methodeService) {
    this(
        templateDao,
        defiService,
        objectifService,
        competenceService,
        methodeService,
        new ImageAssetSanitizer(),
        new ShowcaseHtmlRenderer());
  }

  TemplateStudioService(
      TemplateDao templateDao,
      DefiService defiService,
      ObjectifService objectifService,
      CompetenceService competenceService,
      MethodeService methodeService,
      ImageAssetSanitizer sanitizer,
      ShowcaseHtmlRenderer renderer) {
    this.templateDao = templateDao;
    this.defiService = defiService;
    this.objectifService = objectifService;
    this.competenceService = competenceService;
    this.methodeService = methodeService;
    this.sanitizer = sanitizer;
    this.renderer = renderer;
  }

  public TemplateConfig loadConfig(long userId) {
    requireUserId(userId);
    return templateDao.findConfig(userId).orElseGet(() -> TemplateConfig.defaults(userId));
  }

  public TemplateConfig saveConfig(TemplateConfig config) {
    if (config == null) throw new ValidationException("Configuration is required");
    requireUserId(config.userId());
    String headline = normalize(config.headline());
    String tagline = normalize(config.tagline());
    if (headline.length() > MAX_HEADLINE_LENGTH)
      throw new ValidationException("Headline must not exceed 120 characters");
    if (tagline.length() > MAX_TAGLINE_LENGTH)
      throw new ValidationException("Tagline must not exceed 260 characters");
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
    if (slot == null) throw new ValidationException("Image slot is required");
    return templateDao.deleteAsset(userId, slot);
  }

  public String renderShowcaseHtml(Utilisateur user, TemplateConfig configOverride, Locale locale) {
    if (user == null) throw new ValidationException("Active profile is required");
    requireUserId(user.id());
    TemplateConfig config = configOverride == null ? loadConfig(user.id()) : configOverride;
    Map<TemplateImageSlot, TemplateAsset> assets = loadAssets(user.id());
    List<Defi> challenges = defiService.findAll(user.id());

    long active =
        challenges.stream()
            .filter(d -> d.statut() == DefiStatut.OUVERT || d.statut() == DefiStatut.EN_COURS)
            .count();
    long resolved = challenges.stream().filter(d -> d.statut() == DefiStatut.RÉSOLU).count();
    int rate = challenges.isEmpty() ? 0 : (int) Math.round(resolved * 100.0 / challenges.size());

    LocalDate today = LocalDate.now();
    LocalDate windowStart = today.minusDays(6);
    DateTimeFormatter dayFmt =
        DateTimeFormatter.ofPattern("EE", locale == null ? Locale.FRENCH : locale);
    List<ShowcaseHtmlRenderer.DailyActivity> daily = new ArrayList<>(7);
    long resolvedWeek = 0;
    for (int i = 0; i < 7; i++) {
      LocalDate date = windowStart.plusDays(i);
      long dayCount =
          challenges.stream()
              .filter(
                  d ->
                      d.dateResolution()
                          .map(LocalDateTime::toLocalDate)
                          .filter(date::equals)
                          .isPresent())
              .count();
      resolvedWeek += dayCount;
      daily.add(new ShowcaseHtmlRenderer.DailyActivity(date.format(dayFmt), dayCount));
    }

    // Public-safe projections: strip private abandon reasons, emails, and draft methods
    List<Defi> publicChallenges =
        challenges.stream()
            .filter(d -> d.statut() != DefiStatut.ABANDONNÉ)
            .limit(8)
            .toList();

    List<ShowcaseHtmlRenderer.ObjectiveSummary> objectives = new ArrayList<>();
    for (Objectif objectif : objectifService.findAll(user.id())) {
      if (objectif.statut() == ObjectifStatut.ABANDONNÉ) continue;
      List<Jalon> milestones = objectifService.findMilestones(user.id(), objectif.id());
      double pct =
          objectif.statut() == ObjectifStatut.ATTEINT
              ? 100.0
              : ProgressionCalculator.milestoneProgress(milestones);
      objectives.add(new ShowcaseHtmlRenderer.ObjectiveSummary(objectif, pct));
    }

    List<Competence> skills = competenceService.findAll();
    List<Methode> validatedMethods =
        methodeService.findAll(user.id()).stream().filter(Methode::validee).limit(8).toList();

    ShowcaseHtmlRenderer.ShowcaseData data =
        new ShowcaseHtmlRenderer.ShowcaseData(
            user.nom() == null || user.nom().isBlank() ? "SkillTrack" : user.nom(),
            user.objectifCarriere() == null ? "" : user.objectifCarriere(),
            config,
            assets,
            active,
            resolved,
            resolvedWeek,
            rate,
            daily,
            publicChallenges,
            objectives,
            skills,
            validatedMethods);
    return renderer.render(data, locale);
  }

  public Path exportShowcaseHtml(
      Utilisateur user, TemplateConfig configOverride, Locale locale, Path destination) {
    if (destination == null) throw new ValidationException("Destination path is required");
    String html = renderShowcaseHtml(user, configOverride, locale);
    try {
      Path absolute = destination.toAbsolutePath();
      if (absolute.getParent() != null) Files.createDirectories(absolute.getParent());
      Files.writeString(absolute, html, StandardCharsets.UTF_8);
      return absolute;
    } catch (IOException exception) {
      throw new IllegalStateException("Cannot write SkillTrack HTML showcase", exception);
    }
  }

  private void requireUserId(long userId) {
    if (userId <= 0) throw new ValidationException("Le profil est invalide");
  }

  private String normalize(String value) {
    return value == null ? "" : value.trim();
  }
}
