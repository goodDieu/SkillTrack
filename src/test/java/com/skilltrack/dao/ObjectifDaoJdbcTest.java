package com.skilltrack.dao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skilltrack.model.Jalon;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.model.ObjectifType;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class ObjectifDaoJdbcTest {
  @Test
  void persistsObjectivesAndPreservesHistoricalMilestoneDatesWhenReached() throws Exception {
    try (Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        Statement statement = connection.createStatement()) {
      statement.execute(
          "CREATE TABLE objectif (id INTEGER PRIMARY KEY, user_id INTEGER NOT NULL, titre TEXT NOT NULL, "
              + "description TEXT, type TEXT NOT NULL, date_debut TEXT NOT NULL, date_cible TEXT NOT NULL, "
              + "statut TEXT NOT NULL, priorite INTEGER NOT NULL, motif_abandon TEXT, "
              + "date_creation TEXT NOT NULL, date_maj TEXT NOT NULL)");
      statement.execute(
          "CREATE TABLE jalon (id INTEGER PRIMARY KEY, objectif_id INTEGER NOT NULL, libelle TEXT NOT NULL, "
              + "fait INTEGER NOT NULL DEFAULT 0, date_fait TEXT, ordre INTEGER NOT NULL)");
      statement.execute(
          "CREATE TABLE objectif_competence (objectif_id INTEGER NOT NULL, competence_id INTEGER NOT NULL, "
              + "PRIMARY KEY(objectif_id, competence_id))");
      statement.execute(
          "CREATE TABLE programme (id INTEGER PRIMARY KEY, objectif_id INTEGER NOT NULL)");
      connection.setAutoCommit(false);
      ObjectifDaoJdbc dao = new ObjectifDaoJdbc(connection);
      LocalDate today = LocalDate.now();
      LocalDateTime now = LocalDateTime.now();
      Objectif goal =
          dao.create(
              new Objectif(
                  0,
                  4,
                  "Apprendre Java",
                  "Plan d’étude",
                  ObjectifType.MOYEN_TERME,
                  today,
                  today.plusMonths(2).atTime(18, 30),
                  ObjectifStatut.PLANIFIÉ,
                  4,
                  null,
                  now,
                  now));
      Jalon first = dao.addMilestone(4, goal.id(), "Terminer le premier module");
      dao.addMilestone(4, goal.id(), "Terminer le second module");
      LocalDate pastDate = today.minusDays(10);
      try (PreparedStatement markOld =
          connection.prepareStatement("UPDATE jalon SET fait=1,date_fait=? WHERE id=?")) {
        markOld.setString(1, pastDate.toString());
        markOld.setLong(2, first.id());
        markOld.executeUpdate();
      }
      dao.replaceCompetences(4, goal.id(), List.of(2L, 3L));
      assertThat(dao.findCompetenceIds(4, goal.id())).containsExactly(2L, 3L);
      assertThat(dao.findCompetenceIds(5, goal.id())).isEmpty();
      assertThat(dao.findMilestones(5, goal.id())).isEmpty();
      assertThat(dao.delete(5, goal.id())).isFalse();
      assertThatThrownBy(() -> dao.replaceCompetences(5, goal.id(), List.of(2L)))
          .isInstanceOf(DaoException.class);
      assertThat(dao.findAllForUser(4)).extracting(Objectif::id).containsExactly(goal.id());
      assertThat(dao.findAllForUser(4))
          .extracting(Objectif::titre)
          .containsExactly("Apprendre Java");

      Objectif reached =
          new Objectif(
              goal.id(),
              goal.userId(),
              goal.titre(),
              goal.description(),
              goal.type(),
              goal.dateDebut(),
              goal.dateCible(),
              ObjectifStatut.ATTEINT,
              goal.priorite(),
              null,
              goal.dateCreation(),
              now.plusMinutes(1));
      dao.update(reached);
      List<Jalon> milestones = dao.findMilestones(4, goal.id());
      assertThat(milestones).hasSize(2).allMatch(Jalon::fait);
      assertThat(milestones.get(0).dateFait()).contains(pastDate);
      assertThat(milestones.get(1).dateFait()).contains(today);
      assertThat(dao.findMilestone(5, milestones.get(0).id())).isEmpty();
      assertThat(dao.findMilestone(4, milestones.get(0).id())).contains(milestones.get(0));
      Jalon renamed = dao.updateMilestone(4, milestones.get(0).id(), "Module renomme", today);
      assertThat(renamed.libelle()).isEqualTo("Module renomme");
      assertThat(renamed.dateFait()).contains(today);
      assertThat(dao.updateMilestone(4, milestones.get(0).id(), "Module renomme", null).dateFait())
          .contains(today);
      assertThatThrownBy(() -> dao.updateMilestone(5, milestones.get(0).id(), "Pirate", null))
          .isInstanceOf(DaoException.class);
      assertThat(dao.isProgrammeObjective(4, goal.id())).isFalse();
      statement.execute("INSERT INTO programme(id,objectif_id) VALUES(1," + goal.id() + ")");
      assertThat(dao.isProgrammeObjective(4, goal.id())).isTrue();
      assertThat(dao.isProgrammeObjective(5, goal.id())).isFalse();
      assertThat(dao.deleteMilestone(4, milestones.get(1).id())).isFalse();
      statement.execute("DELETE FROM programme");
      assertThat(dao.deleteMilestone(5, milestones.get(1).id())).isFalse();
      assertThat(dao.deleteMilestone(4, milestones.get(1).id())).isTrue();
      assertThat(dao.findMilestones(4, goal.id()))
          .singleElement()
          .satisfies(milestone -> assertThat(milestone.ordre()).isEqualTo(1));
      assertThat(dao.delete(4, goal.id())).isTrue();
      assertThat(dao.findMilestones(4, goal.id())).isEmpty();
    }
  }
}
