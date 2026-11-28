package com.skilltrack.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.model.Demarche;
import com.skilltrack.model.DemarcheResultat;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class DemarcheDaoJdbcTest {
  @Test
  void persistsAndLoadsStepsWithOptionalElapsedTime() throws Exception {
    try (Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        Statement statement = connection.createStatement()) {
      statement.execute("CREATE TABLE defi (id INTEGER PRIMARY KEY, user_id INTEGER NOT NULL)");
      statement.execute("INSERT INTO defi(id,user_id) VALUES(7,4),(8,5)");
      statement.execute(
          "CREATE TABLE demarche (id INTEGER PRIMARY KEY, defi_id INTEGER NOT NULL, "
              + "description TEXT NOT NULL, date TEXT NOT NULL, resultat TEXT NOT NULL, "
              + "notes TEXT, temps_passe_min INTEGER)");
      DemarcheDaoJdbc dao = new DemarcheDaoJdbc(connection);
      LocalDateTime date = LocalDateTime.of(2026, 11, 21, 17, 0);

      dao.create(
          4, new Demarche(0, 7, "Essai sans temps", date, DemarcheResultat.PARTIEL, "", null));
      dao.create(
          4,
          new Demarche(
              0, 7, "Essai chronométré", date.plusMinutes(5), DemarcheResultat.SUCCÈS, "OK", 25));
      dao.create(5, new Demarche(0, 8, "Autre profil", date, DemarcheResultat.PARTIEL, "", null));

      assertThat(dao.findByDefiId(4, 7))
          .extracting(Demarche::description)
          .containsExactly("Essai chronométré", "Essai sans temps");
      assertThat(dao.findByDefiId(5, 7)).isEmpty();
      assertThat(dao.findByDefiId(4, 8)).isEmpty();
      assertThat(dao.findByDefiId(4, 7))
          .extracting(Demarche::tempsPasseMin)
          .containsExactly(25, null);
    }
  }
}
