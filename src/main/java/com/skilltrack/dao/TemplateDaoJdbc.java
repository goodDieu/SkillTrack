package com.skilltrack.dao;

import com.skilltrack.config.ConnectionProvider;
import com.skilltrack.model.TemplateAsset;
import com.skilltrack.model.TemplateConfig;
import com.skilltrack.model.TemplateImageSlot;
import com.skilltrack.model.TemplateStyle;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

public final class TemplateDaoJdbc implements TemplateDao {
  private final JdbcConnectionAccess connections;

  public TemplateDaoJdbc(Connection connection) {
    this.connections = new JdbcConnectionAccess(connection);
  }

  public TemplateDaoJdbc(ConnectionProvider connectionProvider) {
    this.connections = new JdbcConnectionAccess(connectionProvider);
  }

  @Override
  public Optional<TemplateConfig> findConfig(long userId) {
    return connections.read(
        "Unable to read template settings",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement("SELECT * FROM template_settings WHERE user_id=?")) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
              return result.next() ? Optional.of(mapConfig(result)) : Optional.empty();
            }
          }
        });
  }

  @Override
  public TemplateConfig saveConfig(TemplateConfig config) {
    return connections.write(
        "Unable to save template settings",
        connection -> {
          LocalDateTime updatedAt = LocalDateTime.now();
          String sql =
              "INSERT INTO template_settings(user_id,template_id,headline,tagline,motion_enabled,"
                  + "show_kpis,show_weekly_chart,show_challenges,show_objectives,show_skills,"
                  + "show_methods,date_maj) VALUES(?,?,?,?,?,?,?,?,?,?,?,?) "
                  + "ON CONFLICT(user_id) DO UPDATE SET "
                  + "template_id=excluded.template_id,"
                  + "headline=excluded.headline,"
                  + "tagline=excluded.tagline,"
                  + "motion_enabled=excluded.motion_enabled,"
                  + "show_kpis=excluded.show_kpis,"
                  + "show_weekly_chart=excluded.show_weekly_chart,"
                  + "show_challenges=excluded.show_challenges,"
                  + "show_objectives=excluded.show_objectives,"
                  + "show_skills=excluded.show_skills,"
                  + "show_methods=excluded.show_methods,"
                  + "date_maj=excluded.date_maj";
          try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, config.userId());
            statement.setString(2, config.style().name());
            statement.setString(3, config.headline());
            statement.setString(4, config.tagline());
            statement.setInt(5, config.motionEnabled() ? 1 : 0);
            statement.setInt(6, config.showKpis() ? 1 : 0);
            statement.setInt(7, config.showWeeklyChart() ? 1 : 0);
            statement.setInt(8, config.showChallenges() ? 1 : 0);
            statement.setInt(9, config.showObjectives() ? 1 : 0);
            statement.setInt(10, config.showSkills() ? 1 : 0);
            statement.setInt(11, config.showMethods() ? 1 : 0);
            statement.setString(12, updatedAt.toString());
            statement.executeUpdate();
          }
          return new TemplateConfig(
              config.userId(),
              config.style(),
              config.headline(),
              config.tagline(),
              config.motionEnabled(),
              config.showKpis(),
              config.showWeeklyChart(),
              config.showChallenges(),
              config.showObjectives(),
              config.showSkills(),
              config.showMethods(),
              updatedAt);
        });
  }

  @Override
  public Map<TemplateImageSlot, TemplateAsset> findAssets(long userId) {
    return connections.read(
        "Unable to read template images",
        connection -> {
          Map<TemplateImageSlot, TemplateAsset> assets = new EnumMap<>(TemplateImageSlot.class);
          try (PreparedStatement statement =
              connection.prepareStatement("SELECT * FROM template_asset WHERE user_id=?")) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
              while (result.next()) {
                TemplateAsset asset = mapAsset(result);
                assets.put(asset.slot(), asset);
              }
            }
          }
          return assets;
        });
  }

  @Override
  public TemplateAsset saveAsset(TemplateAsset asset) {
    return connections.write(
        "Unable to save template image",
        connection -> {
          LocalDateTime updatedAt = LocalDateTime.now();
          String sql =
              "INSERT INTO template_asset(user_id,slot,mime_type,image_data,date_maj) "
                  + "VALUES(?,?,?,?,?) "
                  + "ON CONFLICT(user_id,slot) DO UPDATE SET "
                  + "mime_type=excluded.mime_type,"
                  + "image_data=excluded.image_data,"
                  + "date_maj=excluded.date_maj";
          try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, asset.userId());
            statement.setString(2, asset.slot().name());
            statement.setString(3, asset.mimeType());
            statement.setBytes(4, asset.imageData());
            statement.setString(5, updatedAt.toString());
            statement.executeUpdate();
          }
          return new TemplateAsset(
              asset.userId(), asset.slot(), asset.mimeType(), asset.imageData(), updatedAt);
        });
  }

  @Override
  public boolean deleteAsset(long userId, TemplateImageSlot slot) {
    return connections.write(
        "Unable to delete template image",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "DELETE FROM template_asset WHERE user_id=? AND slot=?")) {
            statement.setLong(1, userId);
            statement.setString(2, slot.name());
            return statement.executeUpdate() == 1;
          }
        });
  }

  private TemplateConfig mapConfig(ResultSet result) throws SQLException {
    return new TemplateConfig(
        result.getLong("user_id"),
        TemplateStyle.fromStorage(result.getString("template_id")),
        result.getString("headline"),
        result.getString("tagline"),
        result.getInt("motion_enabled") != 0,
        result.getInt("show_kpis") != 0,
        result.getInt("show_weekly_chart") != 0,
        result.getInt("show_challenges") != 0,
        result.getInt("show_objectives") != 0,
        result.getInt("show_skills") != 0,
        result.getInt("show_methods") != 0,
        LocalDateTime.parse(result.getString("date_maj").replace(' ', 'T')));
  }

  private TemplateAsset mapAsset(ResultSet result) throws SQLException {
    return new TemplateAsset(
        result.getLong("user_id"),
        TemplateImageSlot.valueOf(result.getString("slot")),
        result.getString("mime_type"),
        result.getBytes("image_data"),
        LocalDateTime.parse(result.getString("date_maj").replace(' ', 'T')));
  }
}
