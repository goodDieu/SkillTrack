package com.skilltrack.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.model.TemplateAsset;
import com.skilltrack.model.TemplateConfig;
import com.skilltrack.model.TemplateImageSlot;
import com.skilltrack.model.TemplateStyle;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class TemplateDaoJdbcTest {
  @Test
  void upsertsConfigAndSharedImageBlobsScopedByUser() throws Exception {
    try (Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        Statement statement = connection.createStatement()) {
      statement.execute("PRAGMA foreign_keys = ON");
      statement.execute("CREATE TABLE utilisateur (id INTEGER PRIMARY KEY, nom TEXT NOT NULL)");
      statement.execute("INSERT INTO utilisateur(id,nom) VALUES(1,'Alice'),(2,'Bob')");
      statement.execute(
          "CREATE TABLE template_settings (user_id INTEGER PRIMARY KEY, "
              + "template_id TEXT NOT NULL DEFAULT 'PAPER_CUTOUT', headline TEXT, tagline TEXT, "
              + "motion_enabled INTEGER NOT NULL DEFAULT 1, show_kpis INTEGER NOT NULL DEFAULT 1, "
              + "show_weekly_chart INTEGER NOT NULL DEFAULT 1, show_challenges INTEGER NOT NULL DEFAULT 1, "
              + "show_objectives INTEGER NOT NULL DEFAULT 1, show_skills INTEGER NOT NULL DEFAULT 1, "
              + "show_methods INTEGER NOT NULL DEFAULT 1, date_maj TEXT NOT NULL, "
              + "FOREIGN KEY (user_id) REFERENCES utilisateur(id) ON DELETE CASCADE)");
      statement.execute(
          "CREATE TABLE template_asset (user_id INTEGER NOT NULL, "
              + "slot TEXT NOT NULL CHECK (slot IN ('HERO_BANNER','PROFILE_AVATAR','CARD_TEXTURE')), "
              + "mime_type TEXT NOT NULL, image_data BLOB NOT NULL, date_maj TEXT NOT NULL, "
              + "PRIMARY KEY (user_id, slot), "
              + "FOREIGN KEY (user_id) REFERENCES utilisateur(id) ON DELETE CASCADE)");
      connection.setAutoCommit(false);

      TemplateDaoJdbc dao = new TemplateDaoJdbc(connection);
      assertThat(dao.findConfig(1)).isEmpty();

      TemplateConfig saved =
          dao.saveConfig(
              new TemplateConfig(
                  1,
                  TemplateStyle.CLAYMATION,
                  "Alice's Portfolio",
                  "Java Craft",
                  true,
                  true,
                  true,
                  true,
                  false,
                  true,
                  false,
                  LocalDateTime.now()));
      assertThat(saved.style()).isEqualTo(TemplateStyle.CLAYMATION);
      assertThat(dao.findConfig(1)).isPresent();
      assertThat(dao.findConfig(1).orElseThrow().showObjectives()).isFalse();
      assertThat(dao.findConfig(2)).isEmpty();

      byte[] bytes = new byte[] {1, 2, 3, 4};
      dao.saveAsset(
          new TemplateAsset(
              1, TemplateImageSlot.HERO_BANNER, "image/png", bytes, LocalDateTime.now()));
      assertThat(dao.findAssets(1)).containsKey(TemplateImageSlot.HERO_BANNER);
      assertThat(dao.findAssets(1).get(TemplateImageSlot.HERO_BANNER).imageData())
          .containsExactly(1, 2, 3, 4);
      assertThat(dao.findAssets(2)).isEmpty();

      assertThat(dao.deleteAsset(2, TemplateImageSlot.HERO_BANNER)).isFalse();
      assertThat(dao.deleteAsset(1, TemplateImageSlot.HERO_BANNER)).isTrue();
      assertThat(dao.findAssets(1)).isEmpty();
    }
  }
}
