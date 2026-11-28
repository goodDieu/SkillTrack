package com.skilltrack.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.model.Methode;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MethodeDaoJdbcTest {
  @Test
  void storesMethodsForTheChallengeOwner() throws Exception {
    try (Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        Statement statement = connection.createStatement()) {
      statement.execute(
          "CREATE TABLE defi (id INTEGER PRIMARY KEY, user_id INTEGER NOT NULL, titre TEXT NOT NULL)");
      statement.execute(
          "CREATE TABLE methode (id INTEGER PRIMARY KEY, defi_id INTEGER NOT NULL, demarche_id INTEGER, "
              + "nom TEXT NOT NULL, description TEXT, snippet TEXT, sources TEXT, validee INTEGER NOT NULL, "
              + "date_creation TEXT NOT NULL, date_maj TEXT NOT NULL)");
      statement.execute("INSERT INTO defi(id,user_id,titre) VALUES(3,8,'Défi SQL')");
      connection.setAutoCommit(false);
      MethodeDaoJdbc dao = new MethodeDaoJdbc(connection);
      LocalDateTime now = LocalDateTime.now();
      Methode created =
          dao.create(
              8,
              new Methode(
                  0,
                  3,
                  Optional.empty(),
                  "Requête préparée",
                  "Description",
                  "SELECT ?",
                  "Guide",
                  false,
                  now,
                  now));

      assertThat(dao.findAllForUser(8))
          .singleElement()
          .satisfies(method -> {
            assertThat(method.nom()).isEqualTo("Requête préparée");
            assertThat(method.demarcheId()).isEmpty();
          });
      assertThat(dao.findById(8, created.id())).isPresent();
      assertThat(dao.findById(7, created.id())).isEmpty();
      assertThat(dao.delete(7, created.id())).isFalse();
      assertThat(dao.delete(8, created.id())).isTrue();
      assertThat(dao.findAllForUser(8)).isEmpty();
    }
  }
}
