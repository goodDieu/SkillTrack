package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skilltrack.dao.ObjectifDaoJdbc;
import com.skilltrack.model.Jalon;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.model.ObjectifType;
import com.skilltrack.util.ValidationException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Editing and deleting objective milestones against the real migrations. */
class MilestoneEditingTest {
  @TempDir Path tempDir;
  private Connection connection;
  private ObjectifService service;
  private long alice;
  private long bob;
  private Objectif goal;

  @BeforeEach
  void setUp() throws Exception {
    String url = "jdbc:sqlite:" + tempDir.resolve("test.db").toAbsolutePath();
    Flyway.configure()
        .dataSource(url, null, null)
        .locations("classpath:db/migration")
        .load()
        .migrate();
    connection = DriverManager.getConnection(url);
    try (Statement statement = connection.createStatement()) {
      statement.execute("PRAGMA foreign_keys = ON");
      statement.execute(
          "INSERT INTO utilisateur(nom,email,objectif_carriere,date_creation,preferences_json) "
              + "VALUES('Alice','alice@example.test','x','2026-01-01T00:00:00','{}'),"
              + "('Bob','bob@example.test','x','2026-01-01T00:00:00','{}')");
      alice = idOf(statement, "alice@example.test");
      bob = idOf(statement, "bob@example.test");
    }
    service = new ObjectifService(new ObjectifDaoJdbc(connection));
    LocalDateTime now = LocalDateTime.now();
    goal =
        service.create(
            new Objectif(
                0,
                alice,
                "Apprendre Java",
                null,
                ObjectifType.MOYEN_TERME,
                LocalDate.now(),
                LocalDate.now().plusMonths(1).atTime(18, 0),
                ObjectifStatut.EN_COURS,
                3,
                null,
                now,
                now));
  }

  @AfterEach
  void tearDown() throws Exception {
    connection.close();
  }

  @Test
  void renamesAMilestoneAndKeepsItsState() {
    Jalon first = service.addMilestone(alice, goal.id(), "Module 1");
    service.setMilestoneDone(alice, first.id(), true);

    Jalon renamed = service.updateMilestone(alice, first.id(), "  Module 1 revu  ", null);

    assertThat(renamed.libelle()).isEqualTo("Module 1 revu");
    assertThat(renamed.fait()).isTrue();
    assertThat(renamed.dateFait()).contains(LocalDate.now());
    assertThat(renamed.ordre()).isEqualTo(1);
  }

  @Test
  void correctsTheCompletionDateOfADoneMilestoneOnly() {
    Jalon done = service.addMilestone(alice, goal.id(), "Lu");
    Jalon open = service.addMilestone(alice, goal.id(), "A lire");
    service.setMilestoneDone(alice, done.id(), true);
    LocalDate earlier = LocalDate.now().minusDays(3);

    assertThat(service.updateMilestone(alice, done.id(), "Lu", earlier).dateFait())
        .contains(earlier);
    assertThat(service.updateMilestone(alice, open.id(), "A lire", earlier).dateFait()).isEmpty();
    assertThatThrownBy(
            () -> service.updateMilestone(alice, done.id(), "Lu", LocalDate.now().plusDays(1)))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("futur");
  }

  @Test
  void rejectsInvalidLabels() {
    Jalon milestone = service.addMilestone(alice, goal.id(), "Module");

    assertThatThrownBy(() -> service.updateMilestone(alice, milestone.id(), "  ", null))
        .isInstanceOf(ValidationException.class);
    assertThatThrownBy(() -> service.updateMilestone(alice, milestone.id(), "x".repeat(301), null))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("300");
    assertThat(service.findMilestones(alice, goal.id()).get(0).libelle()).isEqualTo("Module");
  }

  @Test
  void deletingRenumbersAndRecomputesProgress() {
    Jalon first = service.addMilestone(alice, goal.id(), "A");
    Jalon second = service.addMilestone(alice, goal.id(), "B");
    service.addMilestone(alice, goal.id(), "C");
    service.setMilestoneDone(alice, first.id(), true);
    assertThat(service.progress(alice, goal.id()))
        .isCloseTo(33.3, org.assertj.core.data.Offset.offset(0.1));

    assertThat(service.deleteMilestone(alice, second.id())).isTrue();

    List<Jalon> remaining = service.findMilestones(alice, goal.id());
    assertThat(remaining).extracting(Jalon::libelle).containsExactly("A", "C");
    assertThat(remaining).extracting(Jalon::ordre).containsExactly(1, 2);
    assertThat(service.progress(alice, goal.id())).isEqualTo(50.0);
    Jalon added = service.addMilestone(alice, goal.id(), "D");
    assertThat(added.ordre()).isEqualTo(3);
  }

  @Test
  void anotherProfileCannotEditOrDeleteTheMilestone() {
    Jalon milestone = service.addMilestone(alice, goal.id(), "Prive");

    assertThatThrownBy(() -> service.updateMilestone(bob, milestone.id(), "Pirate", null))
        .isInstanceOf(ValidationException.class);
    assertThatThrownBy(() -> service.deleteMilestone(bob, milestone.id()))
        .isInstanceOf(ValidationException.class);
    assertThat(service.isProgrammeObjective(bob, goal.id())).isFalse();
    assertThat(service.findMilestones(alice, goal.id()))
        .extracting(Jalon::libelle)
        .containsExactly("Prive");
  }

  @Test
  void deletingAMissingMilestoneIsReported() {
    assertThatThrownBy(() -> service.deleteMilestone(alice, 999))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("n’existe plus");
  }

  private static long idOf(Statement statement, String email) throws Exception {
    try (ResultSet rs =
        statement.executeQuery("SELECT id FROM utilisateur WHERE email='" + email + "'")) {
      rs.next();
      return rs.getLong(1);
    }
  }
}
