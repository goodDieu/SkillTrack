package com.skilltrack.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skilltrack.model.Competence;
import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import com.skilltrack.model.Methode;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.TemplateAsset;
import com.skilltrack.model.TemplateConfig;
import com.skilltrack.model.TemplateImageSlot;
import com.skilltrack.model.TemplateStyle;
import com.skilltrack.util.HtmlSanitizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Renders a 100% self-contained, offline-only HTML5 showcase containing all 4 selectable styles
 * (Paper Cutout, Mineral Plum, Vector, Claymation), embedded custom user images, strict CSP, print
 * PDF styling, and a zero-dependency HTML5 Canvas 1200x630 share-card PNG exporter.
 */
public final class ShowcaseHtmlRenderer {
  private static final ObjectMapper JSON = new ObjectMapper();

  public String render(ShowcaseData data, Locale locale) {
    Locale safeLocale = locale == null ? Locale.FRENCH : locale;
    boolean en = "en".equalsIgnoreCase(safeLocale.getLanguage());
    TemplateConfig cfg = data.config();
    String headline =
        cfg.headline() != null && !cfg.headline().isBlank()
            ? cfg.headline().trim()
            : data.displayName();
    String tagline =
        cfg.tagline() != null && !cfg.tagline().isBlank()
            ? cfg.tagline().trim()
            : (data.careerGoal() == null ? "" : data.careerGoal().trim());

    String heroUri =
        data.assets().containsKey(TemplateImageSlot.HERO_BANNER)
            ? data.assets().get(TemplateImageSlot.HERO_BANNER).toDataUri()
            : "";
    String avatarUri =
        data.assets().containsKey(TemplateImageSlot.PROFILE_AVATAR)
            ? data.assets().get(TemplateImageSlot.PROFILE_AVATAR).toDataUri()
            : "";
    String textureUri =
        data.assets().containsKey(TemplateImageSlot.CARD_TEXTURE)
            ? data.assets().get(TemplateImageSlot.CARD_TEXTURE).toDataUri()
            : "";

    String initials = computeInitials(data.displayName());
    String generatedDate =
        LocalDate.now().format(DateTimeFormatter.ofPattern("d MMMM yyyy", safeLocale));

    StringBuilder html = new StringBuilder(16_384);
    html.append("<!DOCTYPE html>\n<html lang=\"").append(en ? "en" : "fr").append("\">\n<head>\n");
    html.append("<meta charset=\"utf-8\">\n");
    html.append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">\n");
    html.append(
        "<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; "
            + "style-src 'unsafe-inline'; script-src 'unsafe-inline'; img-src data:;\">\n");
    html.append("<title>SkillTrack — ").append(HtmlSanitizer.escape(headline)).append("</title>\n");
    html.append("<style>\n").append(buildCss(textureUri)).append("\n</style>\n");
    html.append("</head>\n");
    html.append("<body data-style=\"")
        .append(cfg.style().slug())
        .append("\" data-motion=\"")
        .append(cfg.motionEnabled() ? "on" : "off")
        .append("\">\n");

    // Top studio bar (hidden in print)
    html.append("<header class=\"topbar no-print\">\n");
    html.append(
            "  <div class=\"brand\"><span class=\"brand-dot\"></span><strong>SkillTrack</strong>"
                + "<span class=\"brand-sub\">")
        .append(en ? "Offline Portfolio Showcase" : "Vitrine hors-ligne")
        .append("</span></div>\n");
    html.append("  <nav class=\"style-tabs\" role=\"tablist\" aria-label=\"Style\">\n");
    appendStyleTab(
        html, TemplateStyle.PAPER_CUTOUT, cfg.style(), en ? "Paper Cutout" : "Papier découpé");
    appendStyleTab(
        html, TemplateStyle.MOTION_3D, cfg.style(), en ? "Mineral Plum" : "Prune minérale");
    appendStyleTab(html, TemplateStyle.VECTOR, cfg.style(), en ? "Vector" : "Vectoriel");
    appendStyleTab(html, TemplateStyle.CLAYMATION, cfg.style(), "Claymation");
    html.append("  </nav>\n");
    html.append("  <div class=\"toolbar-actions\">\n");
    html.append("    <button type=\"button\" id=\"toggleMotion\" class=\"btn-ghost\">")
        .append(
            cfg.motionEnabled()
                ? (en ? "Motion: ON" : "Animations : ON")
                : (en ? "Motion: OFF" : "Animations : OFF"))
        .append("</button>\n");
    html.append("    <button type=\"button\" id=\"exportPng\" class=\"btn-primary\">")
        .append(en ? "Save PNG Card" : "Exporter PNG")
        .append("</button>\n");
    html.append("    <button type=\"button\" id=\"printPdf\" class=\"btn-ghost\">")
        .append(en ? "Print / PDF" : "Imprimer / PDF")
        .append("</button>\n");
    html.append("  </div>\n");
    html.append("</header>\n");

    html.append("<main class=\"shell\">\n");

    // Hero Banner with custom image slot & avatar medallion
    html.append("  <section class=\"hero card-surface\">\n");
    html.append("    <div class=\"tape tape-left\" aria-hidden=\"true\"></div>\n");
    html.append("    <div class=\"tape tape-right\" aria-hidden=\"true\"></div>\n");
    if (!heroUri.isEmpty()) {
      html.append("    <div class=\"hero-media\" style=\"background-image:url('")
          .append(heroUri)
          .append("')\"></div>\n");
    } else {
      html.append("    <div class=\"hero-media hero-fallback\" aria-hidden=\"true\"></div>\n");
    }
    html.append("    <div class=\"hero-scrim\"></div>\n");
    html.append("    <div class=\"hero-content\">\n");
    html.append("      <div class=\"avatar-frame\">\n");
    if (!avatarUri.isEmpty()) {
      html.append("        <img src=\"")
          .append(avatarUri)
          .append("\" alt=\"")
          .append(HtmlSanitizer.escape(data.displayName()))
          .append("\">\n");
    } else {
      html.append("        <span class=\"avatar-initials\">")
          .append(HtmlSanitizer.escape(initials))
          .append("</span>\n");
    }
    html.append("      </div>\n");
    html.append("      <div class=\"hero-copy\">\n");
    html.append("        <span class=\"pill-meta\">SkillTrack · ")
        .append(HtmlSanitizer.escape(generatedDate))
        .append("</span>\n");
    html.append("        <h1>").append(HtmlSanitizer.escape(headline)).append("</h1>\n");
    if (!tagline.isBlank()) {
      html.append("        <p class=\"tagline\">")
          .append(HtmlSanitizer.escape(tagline))
          .append("</p>\n");
    }
    html.append("      </div>\n");
    html.append("    </div>\n");
    html.append("  </section>\n");

    // KPI Cards
    if (cfg.showKpis()) {
      html.append("  <section class=\"kpi-grid\">\n");
      appendKpi(
          html,
          en ? "Active Challenges" : "Défis actifs",
          String.valueOf(data.activeCount()),
          en ? "Open or in progress" : "Ouverts ou en cours");
      appendKpi(
          html,
          en ? "Resolved" : "Défis résolus",
          String.valueOf(data.resolvedCount()),
          en ? "Total completed" : "Depuis le début");
      appendKpi(
          html,
          en ? "Last 7 Days" : "7 derniers jours",
          String.valueOf(data.resolvedLastSevenDays()),
          en ? "Weekly momentum" : "Rythme hebdomadaire");
      appendKpi(
          html,
          en ? "Resolution Rate" : "Taux de résolution",
          data.resolutionRatePercent() + " %",
          en ? "Completed / total" : "Résolus sur le total");
      html.append("  </section>\n");
    }

    // Two-column mid grid: Weekly chart + Recent challenges
    if (cfg.showWeeklyChart() || cfg.showChallenges()) {
      html.append("  <section class=\"two-col\">\n");
      if (cfg.showWeeklyChart()) {
        html.append("    <article class=\"panel card-surface\">\n");
        html.append("      <div class=\"panel-head\"><h2>")
            .append(en ? "7-Day Activity Curve" : "Activité des 7 derniers jours")
            .append("</h2><span class=\"badge\">")
            .append(data.resolvedLastSevenDays())
            .append(" ")
            .append(en ? "resolved" : "résolus")
            .append("</span></div>\n");
        html.append(buildWeeklySvgChart(data.dailyActivity()));
        html.append("    </article>\n");
      }
      if (cfg.showChallenges()) {
        html.append("    <article class=\"panel card-surface\">\n");
        html.append("      <div class=\"panel-head\"><h2>")
            .append(en ? "Recent Challenges" : "Défis récents")
            .append("</h2><span class=\"badge\">")
            .append(data.recentChallenges().size())
            .append("</span></div>\n");
        if (data.recentChallenges().isEmpty()) {
          html.append("      <p class=\"muted\">")
              .append(en ? "No challenges recorded yet." : "Aucun défi enregistré pour le moment.")
              .append("</p>\n");
        } else {
          html.append("      <ul class=\"item-list\">\n");
          for (Defi defi : data.recentChallenges()) {
            html.append("        <li><div><strong>")
                .append(HtmlSanitizer.escape(defi.titre()))
                .append("</strong><span class=\"sub-meta\">")
                .append(HtmlSanitizer.escape(defi.categorie() == null ? "" : defi.categorie()))
                .append(" · ")
                .append(defi.difficulte())
                .append("/5</span></div><span class=\"status-pill\">")
                .append(HtmlSanitizer.escape(statusLabel(defi.statut(), en)))
                .append("</span></li>\n");
          }
          html.append("      </ul>\n");
        }
        html.append("    </article>\n");
      }
      html.append("  </section>\n");
    }

    // Objectives & Skills
    if (cfg.showObjectives() || cfg.showSkills()) {
      html.append("  <section class=\"two-col\">\n");
      if (cfg.showObjectives()) {
        html.append("    <article class=\"panel card-surface\">\n");
        html.append("      <div class=\"panel-head\"><h2>")
            .append(en ? "Objectives & Milestones" : "Objectifs & jalons")
            .append("</h2><span class=\"badge\">")
            .append(data.objectives().size())
            .append("</span></div>\n");
        if (data.objectives().isEmpty()) {
          html.append("      <p class=\"muted\">")
              .append(en ? "No active objectives." : "Aucun objectif enregistré.")
              .append("</p>\n");
        } else {
          html.append("      <div class=\"bars\">\n");
          for (ObjectiveSummary obj : data.objectives()) {
            int pct = (int) Math.round(Math.max(0, Math.min(100, obj.progressPercent())));
            html.append("        <div class=\"bar-item\"><div class=\"bar-head\"><span>")
                .append(HtmlSanitizer.escape(obj.objectif().titre()))
                .append("</span><strong>")
                .append(pct)
                .append(
                    " %</strong></div><div class=\"bar-track\"><div class=\"bar-fill\" style=\"width:")
                .append(pct)
                .append("%\"></div></div></div>\n");
          }
          html.append("      </div>\n");
        }
        html.append("    </article>\n");
      }
      if (cfg.showSkills()) {
        html.append("    <article class=\"panel card-surface\">\n");
        html.append("      <div class=\"panel-head\"><h2>")
            .append(en ? "Skills Matrix" : "Compétences")
            .append("</h2><span class=\"badge\">")
            .append(data.skills().size())
            .append("</span></div>\n");
        if (data.skills().isEmpty()) {
          html.append("      <p class=\"muted\">")
              .append(en ? "No skills tracked yet." : "Aucune compétence suivie.")
              .append("</p>\n");
        } else {
          html.append("      <div class=\"bars\">\n");
          for (Competence skill : data.skills()) {
            int pct = Math.max(0, Math.min(100, skill.niveauActuel() * 20));
            html.append("        <div class=\"bar-item\"><div class=\"bar-head\"><span>")
                .append(HtmlSanitizer.escape(skill.nom()))
                .append("</span><strong>")
                .append(skill.niveauActuel())
                .append("/5 → ")
                .append(skill.niveauCible())
                .append(
                    "/5</strong></div><div class=\"bar-track\"><div class=\"bar-fill\" style=\"width:")
                .append(pct)
                .append("%\"></div></div></div>\n");
          }
          html.append("      </div>\n");
        }
        html.append("    </article>\n");
      }
      html.append("  </section>\n");
    }

    // Validated reusable methods
    if (cfg.showMethods()) {
      html.append("  <section class=\"panel card-surface\">\n");
      html.append("    <div class=\"panel-head\"><h2>")
          .append(en ? "Validated Reusable Methods" : "Méthodes validées")
          .append("</h2><span class=\"badge\">")
          .append(data.validatedMethods().size())
          .append("</span></div>\n");
      if (data.validatedMethods().isEmpty()) {
        html.append("    <p class=\"muted\">")
            .append(en ? "No validated methods published yet." : "Aucune méthode validée publiée.")
            .append("</p>\n");
      } else {
        html.append("    <div class=\"method-grid\">\n");
        for (Methode method : data.validatedMethods()) {
          html.append("      <div class=\"method-card\"><h3>")
              .append(HtmlSanitizer.escape(method.nom()))
              .append("</h3><p>")
              .append(
                  HtmlSanitizer.escape(
                      method.description() == null ? "" : truncate(method.description(), 220)))
              .append("</p></div>\n");
        }
        html.append("    </div>\n");
      }
      html.append("  </section>\n");
    }

    html.append("  <footer class=\"foot\">SkillTrack · ")
        .append(
            en
                ? "100% offline local showcase — no external requests"
                : "Vitrine 100 % locale hors-ligne — aucune requête externe")
        .append("</footer>\n");
    html.append("</main>\n");

    // Embedded sanitized payload for offline Canvas PNG card renderer
    html.append("<script>\nconst SHOWCASE = ")
        .append(safeJsonPayload(data, headline, tagline, heroUri, avatarUri, en))
        .append(";\n")
        .append(buildInlineScript(en))
        .append("\n</script>\n");
    html.append("</body>\n</html>\n");
    return html.toString();
  }

  private void appendStyleTab(
      StringBuilder html, TemplateStyle style, TemplateStyle active, String label) {
    html.append("    <button type=\"button\" class=\"style-tab")
        .append(style == active ? " active" : "")
        .append("\" data-target-style=\"")
        .append(style.slug())
        .append("\" role=\"tab\" aria-selected=\"")
        .append(style == active)
        .append("\">")
        .append(HtmlSanitizer.escape(label))
        .append("</button>\n");
  }

  private void appendKpi(StringBuilder html, String label, String value, String caption) {
    html.append("    <article class=\"kpi card-surface\">")
        .append("<span class=\"kpi-label\">")
        .append(HtmlSanitizer.escape(label))
        .append("</span><strong class=\"kpi-value\">")
        .append(HtmlSanitizer.escape(value))
        .append("</strong><span class=\"kpi-cap\">")
        .append(HtmlSanitizer.escape(caption))
        .append("</span></article>\n");
  }

  private String buildWeeklySvgChart(List<DailyActivity> points) {
    int width = 520;
    int height = 190;
    int padX = 36;
    int padTop = 22;
    int padBottom = 34;
    long maxVal = Math.max(1, points.stream().mapToLong(DailyActivity::count).max().orElse(1));
    int count = Math.max(1, points.size());
    double stepX = count == 1 ? 0 : (double) (width - padX * 2) / (count - 1);
    double usableH = height - padTop - padBottom;
    double baselineY = height - padBottom;

    StringBuilder path = new StringBuilder();
    StringBuilder area = new StringBuilder();
    StringBuilder dots = new StringBuilder();
    StringBuilder labels = new StringBuilder();
    for (int i = 0; i < points.size(); i++) {
      DailyActivity pt = points.get(i);
      double x = padX + i * stepX;
      double y = padTop + usableH - (usableH * pt.count() / maxVal);
      if (i == 0) {
        path.append(String.format(Locale.ROOT, "M %.1f %.1f", x, y));
        area.append(String.format(Locale.ROOT, "M %.1f %.1f L %.1f %.1f", x, baselineY, x, y));
      } else {
        path.append(String.format(Locale.ROOT, " L %.1f %.1f", x, y));
        area.append(String.format(Locale.ROOT, " L %.1f %.1f", x, y));
      }
      if (i == points.size() - 1) {
        area.append(String.format(Locale.ROOT, " L %.1f %.1f Z", x, baselineY));
      }
      dots.append(
          String.format(
              Locale.ROOT, "<circle class=\"chart-dot\" cx=\"%.1f\" cy=\"%.1f\" r=\"5\"/>", x, y));
      labels.append(
          String.format(
              Locale.ROOT,
              "<text class=\"chart-lbl\" x=\"%.1f\" y=\"%d\" text-anchor=\"middle\">%s</text>",
              x,
              height - 10,
              HtmlSanitizer.escape(pt.dayLabel())));
    }
    return "<svg class=\"weekly-svg\" viewBox=\"0 0 "
        + width
        + " "
        + height
        + "\" role=\"img\" aria-label=\"7-day activity\">"
        + "<path class=\"chart-area\" d=\""
        + area
        + "\"/>"
        + "<path class=\"chart-line\" d=\""
        + path
        + "\"/>"
        + dots
        + labels
        + "</svg>\n";
  }

  private String safeJsonPayload(
      ShowcaseData data,
      String headline,
      String tagline,
      String heroUri,
      String avatarUri,
      boolean en) {
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("headline", headline);
    payload.put("tagline", tagline);
    payload.put("heroUri", heroUri);
    payload.put("avatarUri", avatarUri);
    payload.put("initials", computeInitials(data.displayName()));
    payload.put("active", data.activeCount());
    payload.put("resolved", data.resolvedCount());
    payload.put("week", data.resolvedLastSevenDays());
    payload.put("rate", data.resolutionRatePercent());
    payload.put("lang", en ? "en" : "fr");
    payload.put(
        "days",
        data.dailyActivity().stream()
            .map(d -> Map.of("label", d.dayLabel(), "count", d.count()))
            .toList());
    try {
      return JSON.writeValueAsString(payload)
          .replace("<", "\\u003c")
          .replace(">", "\\u003e")
          .replace("&", "\\u0026")
          .replace("\u2028", "\\u2028")
          .replace("\u2029", "\\u2029");
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("Cannot serialize showcase payload", exception);
    }
  }

  private static String statusLabel(DefiStatut statut, boolean en) {
    if (statut == null) return "";
    return switch (statut) {
      case OUVERT -> en ? "Open" : "Ouvert";
      case EN_COURS -> en ? "In Progress" : "En cours";
      case RÉSOLU -> en ? "Resolved" : "Résolu";
      case ABANDONNÉ -> en ? "Abandoned" : "Abandonné";
    };
  }

  private static String truncate(String text, int max) {
    if (text.length() <= max) return text;
    return text.substring(0, max - 1).trim() + "…";
  }

  private static String computeInitials(String name) {
    if (name == null || name.isBlank()) return "ST";
    String[] parts = name.trim().split("\\s+");
    String first = parts[0].substring(0, 1);
    return (parts.length == 1 ? first : first + parts[parts.length - 1].substring(0, 1))
        .toUpperCase(Locale.ROOT);
  }

  private String buildCss(String textureUri) {
    String textureRule =
        textureUri.isEmpty()
            ? ""
            : ".card-surface::after{content:'';position:absolute;inset:0;pointer-events:none;"
                + "background-image:url('"
                + textureUri
                + "');background-size:220px;opacity:.08;border-radius:inherit;}";
    return """
    *{box-sizing:border-box}
    :root{--bg:#f7f3e9;--surface:#fffdf8;--text:#232538;--muted:#615b54;--accent:#e07a5f;--accent2:#52796f;--accent3:#e9c46a;--border:#dfd5c5;--radius:16px;--shadow:0 8px 24px rgba(35,37,56,.08);--font:system-ui,-apple-system,'Segoe UI',Roboto,sans-serif;--serif:Georgia,'Times New Roman',serif}
    body{margin:0;background:var(--bg);color:var(--text);font-family:var(--font);line-height:1.5;transition:background .35s ease,color .35s ease}
    .topbar{position:sticky;top:0;z-index:20;display:flex;flex-wrap:wrap;align-items:center;justify-content:space-between;gap:12px;padding:12px 24px;background:var(--surface);border-bottom:1px solid var(--border);backdrop-filter:blur(10px)}
    .brand{display:flex;align-items:center;gap:10px}.brand-dot{width:12px;height:12px;border-radius:50%;background:var(--accent)}.brand-sub{font-size:12px;color:var(--muted)}
    .style-tabs{display:flex;gap:6px;flex-wrap:wrap}
    .style-tab,.btn-ghost,.btn-primary{cursor:pointer;font:inherit;font-size:13px;font-weight:600;border-radius:10px;padding:7px 13px;border:1px solid var(--border);background:var(--surface);color:var(--text);transition:transform .18s ease,background .18s ease}
    .style-tab.active,.btn-primary{background:var(--accent);color:#fff;border-color:transparent}
    .toolbar-actions{display:flex;gap:8px;flex-wrap:wrap}
    .shell{max-width:1180px;margin:28px auto 48px;padding:0 20px;display:flex;flex-direction:column;gap:20px}
    .card-surface{position:relative;overflow:hidden;background:var(--surface);border:1px solid var(--border);border-radius:var(--radius);box-shadow:var(--shadow);transition:transform .25s ease,box-shadow .25s ease}
    """
        + textureRule
        + """
        .hero{min-height:240px;display:flex;align-items:flex-end;padding:28px}
        .hero-media{position:absolute;inset:0;background-size:cover;background-position:center;transition:transform .6s ease}
        .hero-fallback{background:linear-gradient(135deg,var(--accent),var(--accent2) 60%,var(--accent3))}
        .hero-scrim{position:absolute;inset:0;background:linear-gradient(180deg,rgba(15,18,32,.18),rgba(15,18,32,.78))}
        .hero-content{position:relative;z-index:2;display:flex;align-items:center;gap:20px;color:#fff;width:100%}
        .avatar-frame{width:76px;height:76px;border-radius:50%;overflow:hidden;flex:0 0 76px;display:grid;place-items:center;background:var(--accent);border:3px solid rgba(255,255,255,.85);box-shadow:0 8px 20px rgba(0,0,0,.22)}
        .avatar-frame img{width:100%;height:100%;object-fit:cover}.avatar-initials{font-size:26px;font-weight:800;color:#fff}
        .pill-meta{display:inline-block;font-size:11px;font-weight:700;letter-spacing:.08em;text-transform:uppercase;padding:3px 10px;border-radius:999px;background:rgba(255,255,255,.2)}
        .hero h1{margin:6px 0 4px;font-size:clamp(24px,3.2vw,36px);line-height:1.15}.tagline{margin:0;opacity:.92;max-width:720px}
        .tape{display:none;position:absolute;top:-10px;width:86px;height:24px;background:rgba(233,196,106,.88);z-index:5;box-shadow:0 2px 6px rgba(0,0,0,.12)}
        .tape-left{left:36px;transform:rotate(-4deg)}.tape-right{right:42px;transform:rotate(3deg)}
        .kpi-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:16px}
        .kpi{padding:20px;display:flex;flex-direction:column;gap:6px}.kpi-label{font-size:12px;text-transform:uppercase;letter-spacing:.06em;color:var(--muted);font-weight:700}.kpi-value{font-size:36px;line-height:1.05;color:var(--accent)}.kpi-cap{font-size:12px;color:var(--muted)}
        .two-col{display:grid;grid-template-columns:repeat(auto-fit,minmax(320px,1fr));gap:18px}
        .panel{padding:22px}.panel-head{display:flex;align-items:center;justify-content:space-between;margin-bottom:14px}.panel-head h2{margin:0;font-size:18px}
        .badge,.status-pill{font-size:12px;font-weight:700;padding:3px 10px;border-radius:999px;background:color-mix(in srgb,var(--accent) 16%,transparent);color:var(--accent)}
        .weekly-svg{width:100%;height:auto;display:block}.chart-area{fill:color-mix(in srgb,var(--accent) 18%,transparent)}.chart-line{fill:none;stroke:var(--accent);stroke-width:3.5;stroke-linecap:round;stroke-linejoin:round}.chart-dot{fill:var(--surface);stroke:var(--accent);stroke-width:3}.chart-lbl{fill:var(--muted);font-size:12px;font-weight:600}
        .item-list{list-style:none;margin:0;padding:0;display:flex;flex-direction:column;gap:10px}
        .item-list li{display:flex;justify-content:space-between;align-items:center;gap:12px;padding:10px 12px;border-radius:10px;border:1px solid var(--border);background:color-mix(in srgb,var(--bg) 55%,var(--surface))}.sub-meta{display:block;font-size:12px;color:var(--muted)}
        .bars{display:flex;flex-direction:column;gap:12px}.bar-head{display:flex;justify-content:space-between;font-size:13px;margin-bottom:5px}.bar-track{height:10px;border-radius:999px;background:color-mix(in srgb,var(--border) 65%,transparent);overflow:hidden}.bar-fill{height:100%;background:linear-gradient(90deg,var(--accent),var(--accent2));border-radius:999px}
        .method-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:14px}
        .method-card{padding:14px;border-radius:12px;border:1px solid var(--border);background:color-mix(in srgb,var(--bg) 45%,var(--surface))}.method-card h3{margin:0 0 6px;font-size:15px}.method-card p{margin:0;font-size:13px;color:var(--muted)}
        .muted{color:var(--muted);font-size:14px}.foot{text-align:center;color:var(--muted);font-size:12px;padding-top:8px}
        /* Style 1: Paper Cutout */
        body[data-style="paper-cutout"]{--bg:#e8efe6;--surface:#f5f7ef;--text:#1d2c28;--muted:#74817b;--accent:#18866b;--accent2:#d58b65;--accent3:#92ad8e;--border:#d4e0d3;--radius:14px;--shadow:0 4px 0 #dce6da,0 14px 28px rgba(34,55,46,.08)}
        body[data-style="paper-cutout"] .hero h1{font-family:var(--serif)}
        body[data-style="paper-cutout"] .tape{display:block}
        body[data-style="paper-cutout"][data-motion="on"] .card-surface:hover{transform:translateY(-4px) rotate(-.35deg)}
        /* Style 2: Mineral Plum */
        body[data-style="3d-motion"]{--bg:#191824;--surface:#242331;--text:#f1eff8;--muted:#a7a4b9;--accent:#b6a2f5;--accent2:#f0a48d;--accent3:#91b9d8;--border:#393748;--radius:18px;--shadow:0 18px 40px rgba(8,7,18,.38),inset 0 1px 0 rgba(255,255,255,.06);background:radial-gradient(circle at 12% 10%,rgba(182,162,245,.18),transparent 42%),radial-gradient(circle at 88% 82%,rgba(240,164,141,.11),transparent 40%),#191824}
        body[data-style="3d-motion"][data-motion="on"] .card-surface:hover{transform:translateY(-4px);box-shadow:0 20px 42px rgba(182,162,245,.18),inset 0 1px 0 rgba(255,255,255,.1)}
        body[data-style="3d-motion"][data-motion="on"] .chart-dot{animation:pulsePlum 2.4s infinite ease-in-out}
        @keyframes pulsePlum{0%,100%{r:5}50%{r:7}}
        /* Style 3: Editorial Vector */
        body[data-style="vector"]{--bg:#fafafa;--surface:#ffffff;--text:#141414;--muted:#4d4d4d;--accent:#2563eb;--accent2:#ff5a5f;--accent3:#ffd166;--border:#141414;--radius:4px;--shadow:6px 6px 0 #141414;background-image:radial-gradient(#d4d4d8 1px,transparent 1px);background-size:18px 18px}
        body[data-style="vector"] .card-surface,body[data-style="vector"] .style-tab,body[data-style="vector"] .btn-ghost{border-width:2px}
        body[data-style="vector"][data-motion="on"] .card-surface:hover{transform:translate(-3px,-3px);box-shadow:9px 9px 0 #141414}
        /* Style 4: Tactile Claymation */
        body[data-style="claymation"]{--bg:#f2eef9;--surface:#fbf9ff;--text:#2d2547;--muted:#6e648a;--accent:#8b7cf6;--accent2:#ff9f7a;--accent3:#34d399;--border:#e5ddf5;--radius:28px;--shadow:10px 14px 26px rgba(108,92,186,.16),inset -5px -6px 12px rgba(139,124,246,.14),inset 6px 6px 14px rgba(255,255,255,.95)}
        body[data-style="claymation"] .btn-primary,body[data-style="claymation"] .style-tab.active{border-radius:999px;box-shadow:0 8px 16px rgba(139,124,246,.32),inset 0 2px 4px rgba(255,255,255,.5)}
        body[data-style="claymation"][data-motion="on"] .card-surface:hover{transform:scale(1.015) translateY(-4px)}
        @media(prefers-reduced-motion:reduce){*{animation:none!important;transition:none!important}}
        @media print{.no-print{display:none!important}body{background:#fff!important;color:#111!important}.card-surface{box-shadow:none!important;break-inside:avoid}}
        """;
  }

  private String buildInlineScript(boolean en) {
    String onLabel = en ? "Motion: ON" : "Animations : ON";
    String offLabel = en ? "Motion: OFF" : "Animations : OFF";
    String[] kpiLabels =
        en
            ? new String[] {"Active", "Resolved", "Last 7 Days", "Rate"}
            : new String[] {"Actifs", "Résolus", "7 jours", "Taux"};
    return """
    (function(){
      const body=document.body;
      document.querySelectorAll('.style-tab').forEach(btn=>{
        btn.addEventListener('click',()=>{
          const target=btn.getAttribute('data-target-style');
          body.setAttribute('data-style',target);
          document.querySelectorAll('.style-tab').forEach(b=>{
            const act=b===btn;
            b.classList.toggle('active',act);
            b.setAttribute('aria-selected',String(act));
          });
        });
      });
      const motionBtn=document.getElementById('toggleMotion');
      if(motionBtn){
        motionBtn.addEventListener('click',()=>{
          const next=body.getAttribute('data-motion')==='on'?'off':'on';
          body.setAttribute('data-motion',next);
          motionBtn.textContent=next==='on'?'\
    """
        + onLabel
        + "':'"
        + offLabel
        + """
        ';
            });
          }
          const printBtn=document.getElementById('printPdf');
          if(printBtn){printBtn.addEventListener('click',()=>window.print());}
          const palettes={
            'paper-cutout':{bg:'#f7f3e9',card:'#fffdf8',text:'#2b2d42',muted:'#6c665d',accent:'#d96b4e',accent2:'#52796f',border:'#e2d7c5'},
            '3d-motion':{bg:'#0b0e1e',card:'#151a33',text:'#f1f4ff',muted:'#9aa4c7',accent:'#635bff',accent2:'#00d4ff',border:'#29325c'},
            'vector':{bg:'#fafafa',card:'#ffffff',text:'#141414',muted:'#4d4d4d',accent:'#2563eb',accent2:'#ff5a5f',border:'#141414'},
            'claymation':{bg:'#f2eef9',card:'#fbf9ff',text:'#2d2547',muted:'#6e648a',accent:'#8b7cf6',accent2:'#ff9f7a',border:'#e5ddf5'}
          };
          function loadImage(src){
            return new Promise(res=>{
              if(!src){res(null);return;}
              const img=new Image();
              img.onload=()=>res(img);
              img.onerror=()=>res(null);
              img.src=src;
            });
          }
          function roundRect(ctx,x,y,w,h,r){
            ctx.beginPath();ctx.moveTo(x+r,y);ctx.arcTo(x+w,y,x+w,y+h,r);
            ctx.arcTo(x+w,y+h,x,y+h,r);ctx.arcTo(x,y+h,x,y,r);ctx.arcTo(x,y,x+w,y,r);ctx.closePath();
          }
          const pngBtn=document.getElementById('exportPng');
          if(pngBtn){
            pngBtn.addEventListener('click',async()=>{
              const style=body.getAttribute('data-style')||'paper-cutout';
              const p=palettes[style]||palettes['paper-cutout'];
              const c=document.createElement('canvas');c.width=1200;c.height=630;
              const ctx=c.getContext('2d');
              ctx.fillStyle=p.bg;ctx.fillRect(0,0,1200,630);
              const [hero,avatar]=await Promise.all([loadImage(SHOWCASE.heroUri),loadImage(SHOWCASE.avatarUri)]);
              const r=style==='vector'?6:(style==='claymation'?28:18);
              ctx.save();roundRect(ctx,40,36,1120,210,r);ctx.clip();
              if(hero){
                const sc=Math.max(1120/hero.width,210/hero.height);
                const dw=hero.width*sc,dh=hero.height*sc;
                ctx.drawImage(hero,40+(1120-dw)/2,36+(210-dh)/2,dw,dh);
              }else{
                const g=ctx.createLinearGradient(40,36,1160,246);
                g.addColorStop(0,p.accent);g.addColorStop(1,p.accent2);
                ctx.fillStyle=g;ctx.fillRect(40,36,1120,210);
              }
              ctx.fillStyle='rgba(12,15,28,0.58)';ctx.fillRect(40,36,1120,210);
              ctx.restore();
              ctx.save();ctx.beginPath();ctx.arc(112,141,42,0,Math.PI*2);ctx.closePath();ctx.clip();
              if(avatar){ctx.drawImage(avatar,70,99,84,84);}
              else{ctx.fillStyle=p.accent;ctx.fillRect(70,99,84,84);ctx.fillStyle='#fff';ctx.font='bold 28px sans-serif';ctx.textAlign='center';ctx.textBaseline='middle';ctx.fillText(SHOWCASE.initials||'ST',112,141);}
              ctx.restore();
              ctx.fillStyle='#ffffff';ctx.textAlign='left';ctx.textBaseline='alphabetic';
              ctx.font='bold 34px system-ui,sans-serif';ctx.fillText((SHOWCASE.headline||'SkillTrack').slice(0,44),174,132);
              ctx.font='18px system-ui,sans-serif';ctx.fillStyle='rgba(255,255,255,0.88)';
              ctx.fillText((SHOWCASE.tagline||'').slice(0,72),174,166);
              const kpis=[['\
        """
        + kpiLabels[0]
        + "',String(SHOWCASE.active)],['"
        + kpiLabels[1]
        + "',String(SHOWCASE.resolved)],['"
        + kpiLabels[2]
        + "',String(SHOWCASE.week)],['"
        + kpiLabels[3]
        + """
        ',SHOWCASE.rate+' %']];
              kpis.forEach((k,i)=>{
                const x=40+i*286;
                roundRect(ctx,x,272,262,130,r);
                ctx.fillStyle=p.card;ctx.fill();
                ctx.strokeStyle=p.border;ctx.lineWidth=style==='vector'?2.5:1.5;ctx.stroke();
                ctx.fillStyle=p.muted;ctx.font='bold 14px system-ui,sans-serif';ctx.fillText(k[0].toUpperCase(),x+22,308);
                ctx.fillStyle=p.accent;ctx.font='bold 44px system-ui,sans-serif';ctx.fillText(k[1],x+22,368);
              });
              roundRect(ctx,40,424,1120,168,r);
              ctx.fillStyle=p.card;ctx.fill();ctx.strokeStyle=p.border;ctx.stroke();
              const days=SHOWCASE.days||[];
              const maxV=Math.max(1,...days.map(d=>d.count||0));
              if(days.length>1){
                ctx.beginPath();
                days.forEach((d,i)=>{
                  const x=90+i*(1020/(days.length-1));
                  const y=552-((d.count||0)/maxV)*92;
                  if(i===0)ctx.moveTo(x,y);else ctx.lineTo(x,y);
                });
                ctx.strokeStyle=p.accent;ctx.lineWidth=4;ctx.stroke();
                days.forEach((d,i)=>{
                  const x=90+i*(1020/(days.length-1));
                  const y=552-((d.count||0)/maxV)*92;
                  ctx.beginPath();ctx.arc(x,y,6,0,Math.PI*2);ctx.fillStyle=p.card;ctx.fill();ctx.strokeStyle=p.accent;ctx.lineWidth=3;ctx.stroke();
                  ctx.fillStyle=p.muted;ctx.font='600 13px system-ui,sans-serif';ctx.textAlign='center';ctx.fillText(d.label||'',x,578);
                });
              }
              const link=document.createElement('a');
              link.download='skilltrack-showcase-'+style+'.png';
              link.href=c.toDataURL('image/png');
              link.click();
            });
          }
        })();
        """;
  }

  public record DailyActivity(String dayLabel, long count) {}

  public record ObjectiveSummary(Objectif objectif, double progressPercent) {}

  public record ShowcaseData(
      String displayName,
      String careerGoal,
      TemplateConfig config,
      Map<TemplateImageSlot, TemplateAsset> assets,
      long activeCount,
      long resolvedCount,
      long resolvedLastSevenDays,
      int resolutionRatePercent,
      List<DailyActivity> dailyActivity,
      List<Defi> recentChallenges,
      List<ObjectiveSummary> objectives,
      List<Competence> skills,
      List<Methode> validatedMethods) {}
}
