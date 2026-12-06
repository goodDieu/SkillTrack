package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.model.Competence;
import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import com.skilltrack.model.Methode;
import com.skilltrack.model.TemplateAsset;
import com.skilltrack.model.TemplateConfig;
import com.skilltrack.model.TemplateImageSlot;
import com.skilltrack.model.TemplateStyle;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ShowcaseHtmlRendererTest {
  @Test
  void rendersStrictOfflineHtmlWithAllFourStylesEscapingAndEmbeddedImages() {
    TemplateConfig config =
        new TemplateConfig(
            1,
            TemplateStyle.MOTION_3D,
            "My <script>alert(1)</script> Journey",
            "Offline mastery",
            true,
            true,
            true,
            true,
            true,
            true,
            true,
            LocalDateTime.now());
    TemplateAsset hero =
        new TemplateAsset(
            1,
            TemplateImageSlot.HERO_BANNER,
            "image/png",
            new byte[] {(byte) 137, 80, 78, 71},
            LocalDateTime.now());
    Defi defi =
        Defi.builder()
            .id(1)
            .userId(1)
            .titre("Fix <b>SQLite</b> WAL")
            .categorie("Backend")
            .statut(DefiStatut.RÉSOLU)
            .difficulte(4)
            .build();
    Methode method =
        new Methode(
            1,
            1,
            Optional.empty(),
            "Short-lived connections",
            "Always close provider connections",
            "",
            "",
            true,
            LocalDateTime.now(),
            LocalDateTime.now());
    ShowcaseHtmlRenderer.ShowcaseData data =
        new ShowcaseHtmlRenderer.ShowcaseData(
            "Alice",
            "Staff Engineer",
            config,
            Map.of(TemplateImageSlot.HERO_BANNER, hero),
            2,
            5,
            3,
            71,
            List.of(
                new ShowcaseHtmlRenderer.DailyActivity("Mon", 1),
                new ShowcaseHtmlRenderer.DailyActivity("Tue", 2)),
            List.of(defi),
            List.of(),
            List.of(new Competence(1, "Java", 4, 5, "Core")),
            List.of(method));

    String html = new ShowcaseHtmlRenderer().render(data, Locale.ENGLISH);

    assertThat(html)
        .contains("Content-Security-Policy")
        .contains("default-src 'none'")
        .contains("data-style=\"3d-motion\"")
        .contains("data-target-style=\"paper-cutout\"")
        .contains("data-target-style=\"3d-motion\"")
        .contains("data-target-style=\"vector\"")
        .contains("data-target-style=\"claymation\"")
        .contains("data:image/png;base64,")
        .contains("exportPng")
        .contains("@media print")
        .contains("&lt;script&gt;alert(1)&lt;/script&gt;")
        .doesNotContain("<script>alert(1)</script>")
        .doesNotContain("http://")
        .doesNotContain("https://");
  }
}
