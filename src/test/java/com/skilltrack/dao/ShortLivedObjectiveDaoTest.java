package com.skilltrack.dao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skilltrack.config.DatabaseManager;
import com.skilltrack.model.Competence;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.model.ObjectifType;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShortLivedObjectiveDaoTest {
  @TempDir Path tempDirectory;

  @Test
  void objectiveTransactionsUseShortLivedConnectionsAndRollbackAsAUnit() throws Exception {
    try (DatabaseManager manager =
        DatabaseManager.forPath(tempDirectory.resolve("skilltrack.db"))) {
      manager.initialize();
      AtomicInteger openedCount = new AtomicInteger();
      AtomicReference<Connection> lastConnection = new AtomicReference<>();
      var provider =
          (com.skilltrack.config.ConnectionProvider)
              () -> {
                Connection connection = manager.openConnection();
                openedCount.incrementAndGet();
                lastConnection.set(connection);
                return connection;
              };

      Competence competence =
          new CompetenceDaoJdbc(provider).create(new Competence(0, "Java", 1, 3, "Technique"));
      assertClosed(lastConnection);
      LocalDate today = LocalDate.now();
      LocalDateTime now = LocalDateTime.now();
      ObjectifDaoJdbc dao = new ObjectifDaoJdbc(provider);
      Objectif goal =
          dao.create(
              new Objectif(
                  0,
                  1,
                  "Apprendre Java",
                  "",
                  ObjectifType.MOYEN_TERME,
                  today,
                  today.plusMonths(2).atTime(18, 30),
                  ObjectifStatut.PLANIFIÉ,
                  3,
                  null,
                  now,
                  now));
      assertClosed(lastConnection);

      var milestone = dao.addMilestone(1, goal.id(), "Premier module");
      assertClosed(lastConnection);
      assertThat(dao.setMilestoneDone(1, milestone.id(), true).fait()).isTrue();
      assertClosed(lastConnection);
      dao.replaceCompetences(1, goal.id(), List.of(competence.id()));
      assertClosed(lastConnection);
      assertThat(dao.findCompetenceIds(1, goal.id())).containsExactly(competence.id());
      assertClosed(lastConnection);

      assertThatThrownBy(() -> dao.replaceCompetences(1, goal.id(), List.of(Long.MAX_VALUE)))
          .isInstanceOf(DaoException.class);
      assertClosed(lastConnection);
      assertThat(dao.findCompetenceIds(1, goal.id())).containsExactly(competence.id());
      assertClosed(lastConnection);
      assertThat(openedCount).hasValue(8);
    }
  }

  private void assertClosed(AtomicReference<Connection> lastConnection) throws Exception {
    assertThat(lastConnection.get().isClosed()).isTrue();
  }
}
