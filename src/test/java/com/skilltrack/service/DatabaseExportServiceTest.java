package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skilltrack.config.DatabaseManager;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabaseExportServiceTest {
  @TempDir Path tempDirectory;

  @Test
  void exportsBusinessTablesWithoutPasswordMaterial() throws Exception {
    Path database = tempDirectory.resolve("skilltrack.db");
    Path export = tempDirectory.resolve("export.json");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      manager
          .getConnection()
          .createStatement()
          .executeUpdate(
              "UPDATE utilisateur SET mot_de_passe_hash='sensitive-hash', mot_de_passe_sel='sensitive-salt'");
      manager.getConnection().commit();

      new DatabaseExportService().export(manager.getConnection(), export);
    }

    JsonNode root = new ObjectMapper().readTree(Files.readString(export));
    assertThat(root.path("format").asText()).isEqualTo("skilltrack-json-v1");
    JsonNode user = root.path("tables").path("utilisateur").get(0);
    assertThat(user.has("nom")).isTrue();
    assertThat(user.has("mot_de_passe_hash")).isFalse();
    assertThat(user.has("mot_de_passe_sel")).isFalse();
  }

  @Test
  void neverExportsAuthenticationMaterial() throws Exception {
    Path database = tempDirectory.resolve("skilltrack-auth.db");
    Path export = tempDirectory.resolve("export-auth.json");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      AuthService auth = new AuthService(manager.getConnection());
      auth.register("Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());
      auth.createRememberedSession("ada@example.com");

      new DatabaseExportService().export(manager.getConnection(), export);
    }

    JsonNode tables = new ObjectMapper().readTree(Files.readString(export)).path("tables");
    assertThat(tables.has("remembered_session")).isFalse();
    tables.forEach(rows ->
        rows.forEach(row ->
            row.fieldNames()
                .forEachRemaining(column ->
                    assertThat(column)
                        .doesNotContain("hash", "token", "mot_de_passe", "recuperation"))));
  }
}
