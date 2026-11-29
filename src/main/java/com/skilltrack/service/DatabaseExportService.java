package com.skilltrack.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class DatabaseExportService {
  private static final String FORMAT = "skilltrack-json-v1";
  private static final java.util.Set<String> SENSITIVE_COLUMNS =
      java.util.Set.of(
          "mot_de_passe_hash",
          "mot_de_passe_sel",
          "mot_de_passe_iterations",
          "compte_verrouille_jusqua",
          "derniere_connexion",
          "tentatives_echouees",
          "code_recuperation_hash",
          "code_recuperation_sel");

  /** Tables d'infrastructure, d'authentification ou de binaires : jamais exportées en JSON. */
  private static final java.util.Set<String> EXCLUDED_TABLES =
      java.util.Set.of("flyway_schema_history", "remembered_session", "template_asset");

  private final ObjectMapper objectMapper =
      new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

  public void export(Connection connection, Path destination) {
    try {
      Map<String, Object> document = new LinkedHashMap<>();
      document.put("format", FORMAT);
      document.put("exportedAt", Instant.now().toString());
      document.put("tables", readTables(connection));
      Path absolute = destination.toAbsolutePath();
      if (absolute.getParent() != null) Files.createDirectories(absolute.getParent());
      objectMapper.writeValue(absolute.toFile(), document);
    } catch (SQLException | IOException exception) {
      throw new IllegalStateException("Cannot export SkillTrack data", exception);
    }
  }

  private Map<String, List<Map<String, Object>>> readTables(Connection connection)
      throws SQLException {
    Map<String, List<Map<String, Object>>> tables = new LinkedHashMap<>();
    DatabaseMetaData metadata = connection.getMetaData();
    try (ResultSet tableResults = metadata.getTables(null, null, "%", new String[] {"TABLE"})) {
      while (tableResults.next()) {
        String table = tableResults.getString("TABLE_NAME");
        String normalized = table.toLowerCase(Locale.ROOT);
        if (normalized.startsWith("sqlite_") || EXCLUDED_TABLES.contains(normalized)) continue;
        tables.put(table, readTable(connection, table));
      }
    }
    return tables;
  }

  private List<Map<String, Object>> readTable(Connection connection, String table)
      throws SQLException {
    List<Map<String, Object>> rows = new ArrayList<>();
    try (Statement statement = connection.createStatement();
        ResultSet result =
            statement.executeQuery("SELECT * FROM \"" + table.replace("\"", "\"\"") + "\"")) {
      int columns = result.getMetaData().getColumnCount();
      while (result.next()) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (int column = 1; column <= columns; column++) {
          String name = result.getMetaData().getColumnLabel(column);
          if (!SENSITIVE_COLUMNS.contains(name.toLowerCase(Locale.ROOT))) {
            row.put(name, result.getObject(column));
          }
        }
        rows.add(row);
      }
    }
    return rows;
  }
}
