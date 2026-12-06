package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skilltrack.dao.ObjectifDaoJdbc;
import com.skilltrack.dao.ProgrammeDaoJdbc;
import com.skilltrack.model.Jalon;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.model.ObjectifType;
import com.skilltrack.model.Programme;
import com.skilltrack.model.ProgrammeType;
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

/** Integration test against the real Flyway migrations (V1 to latest). */
class ProgrammeServiceTest {
  private static final LocalDate TODAY = LocalDate.of(2026, 3, 10);

  @TempDir Path tempDir;
  private Connection connection;
  private ProgrammeService service;
  private ProgrammeDaoJdbc programmeDao;
  private long alice;
  private long bob;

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
    programmeDao = new ProgrammeDaoJdbc(connection);
    service =
        new ProgrammeService(programmeDao, new ObjectifService(new ObjectifDaoJdbc(connection)));
  }

  @AfterEach
  void tearDown() throws Exception {
    connection.close();
  }

  private static long idOf(Statement statement, String email) throws Exception {
    try (ResultSet rs =
        statement.executeQuery("SELECT id FROM utilisateur WHERE email='" + email + "'")) {
      rs.next();
      return rs.getLong(1);
    }
  }

  private int count(String table) throws Exception {
    try (Statement statement = connection.createStatement();
        ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
      rs.next();
      return rs.getInt(1);
    }
  }

  private Programme startCoran() {
    return service.start(alice, ProgrammeType.LECTURE, "coran-30", "Lire le Coran", TODAY);
  }

  @Test
  void startCreatesProgrammeObjectiveAndOneMilestonePerDay() throws Exception {
    Programme programme = startCoran();

    assertThat(programme.dureeJours()).isEqualTo(30);
    assertThat(count("programme")).isEqualTo(1);
    assertThat(count("objectif")).isEqualTo(1);
    List<Jalon> milestones =
        new ObjectifService(new ObjectifDaoJdbc(connection))
            .findMilestones(alice, programme.objectifId());
    assertThat(milestones).hasSize(30);
    assertThat(milestones.get(0).libelle()).isEqualTo("Jour 1 : Juz' 1 (1:1 - 2:141)");
    assertThat(milestones.get(29).ordre()).isEqualTo(30);

    ProgrammeService.Overview overview = service.overview(alice, programme.id(), TODAY);
    assertThat(overview.currentDay()).isEqualTo(1);
    assertThat(overview.doneDays()).isEmpty();
    assertThat(overview.streak()).isZero();
  }

  @Test
  void customProgrammeUsesOnlyTheUserDefinedDailyPlan() throws Exception {
    Programme programme =
        service.startCustom(
            alice, "Mes révisions", 3, List.of("Chapitre 1", "Exercices", "Révision"), TODAY);

    assertThat(programme.packId()).isEqualTo(ProgrammeService.CUSTOM_PLAN_ID);
    assertThat(programme.dureeJours()).isEqualTo(3);
    List<Jalon> milestones =
        new ObjectifService(new ObjectifDaoJdbc(connection))
            .findMilestones(alice, programme.objectifId());
    assertThat(milestones)
        .extracting(Jalon::libelle)
        .containsExactly("Jour 1 : Chapitre 1", "Jour 2 : Exercices", "Jour 3 : Révision");

    ProgrammeService.Overview overview = service.overview(alice, programme.id(), TODAY);
    assertThat(overview.dailyPlan()).containsExactly("Chapitre 1", "Exercices", "Révision");
    assertThat(overview.currentReading()).isEqualTo("Chapitre 1");
    service.setDayDone(alice, programme.id(), 1, true);
    assertThat(service.overview(alice, programme.id(), TODAY).currentReading())
        .isEqualTo("Exercices");
  }

  @Test
  void updateKeepsProgressForRetainedDaysAndDeletesRemovedDaysAndSessions() throws Exception {
    Programme programme =
        service.startCustom(
            alice, "Mes révisions", 3, List.of("Chapitre 1", "Exercices", "Révision"), TODAY);
    service.setDayDone(alice, programme.id(), 1, true);
    service.recordSession(alice, programme.id(), 3, 25, "à supprimer", TODAY);

    Programme updated =
        service.updateCustom(
            alice,
            programme.id(),
            "Révisions Java",
            2,
            List.of("Bases Java", "Exercices pratiques"));

    assertThat(updated.dureeJours()).isEqualTo(2);
    assertThat(service.overview(alice, programme.id(), TODAY).dailyPlan())
        .containsExactly("Bases Java", "Exercices pratiques");
    assertThat(service.overview(alice, programme.id(), TODAY).doneDays()).containsExactly(1);
    assertThat(service.overview(alice, programme.id(), TODAY).totalMinutes()).isZero();
    assertThat(service.findAll(alice))
        .singleElement()
        .extracting(Programme::packId)
        .isEqualTo(ProgrammeService.CUSTOM_PLAN_ID);
    assertThat(new ObjectifService(new ObjectifDaoJdbc(connection)).findAll(alice))
        .singleElement()
        .extracting(Objectif::titre)
        .isEqualTo("Révisions Java");
    assertThat(count("programme_session")).isZero();
    assertThat(count("jalon")).isEqualTo(2);

    Programme extended =
        service.updateCustom(
            alice,
            programme.id(),
            "Révisions Java",
            4,
            List.of("Bases Java", "Exercices pratiques", "Collections", "Projet"));
    assertThat(service.overview(alice, programme.id(), TODAY).dailyPlan())
        .containsExactly("Bases Java", "Exercices pratiques", "Collections", "Projet");
    assertThat(service.overview(alice, programme.id(), TODAY).doneDays()).containsExactly(1);
    assertThat(extended.dureeJours()).isEqualTo(4);
    assertThat(count("jalon")).isEqualTo(4);
  }

  @Test
  void programmeMilestonesMustBeEditedThroughTheProgramme() throws Exception {
    Programme programme = service.startCustom(alice, "Programme", 1, List.of("Étape"), TODAY);
    Jalon milestone =
        new ObjectifService(new ObjectifDaoJdbc(connection))
            .findMilestones(alice, programme.objectifId())
            .get(0);

    ObjectifService objectifs = new ObjectifService(new ObjectifDaoJdbc(connection));

    assertThat(objectifs.isProgrammeObjective(alice, programme.objectifId())).isTrue();
    assertThatThrownBy(() -> objectifs.deleteMilestone(alice, milestone.id()))
        .isInstanceOf(ValidationException.class)
        .isInstanceOfSatisfying(
            ValidationException.class,
            error -> assertThat(error.key()).isEqualTo(ObjectifService.PROGRAMME_MILESTONE_KEY));
    assertThatThrownBy(() -> objectifs.updateMilestone(alice, milestone.id(), "Autre", null))
        .isInstanceOf(ValidationException.class)
        .isInstanceOfSatisfying(
            ValidationException.class,
            error -> assertThat(error.key()).isEqualTo(ObjectifService.PROGRAMME_MILESTONE_KEY));
    assertThatThrownBy(() -> objectifs.addMilestone(alice, programme.objectifId(), "Jour 2"))
        .isInstanceOf(ValidationException.class)
        .isInstanceOfSatisfying(
            ValidationException.class,
            error -> assertThat(error.key()).isEqualTo(ObjectifService.PROGRAMME_MILESTONE_KEY));
    assertThat(count("jalon")).isEqualTo(1);
    assertThat(service.overview(alice, programme.id(), TODAY).dailyPlan()).containsExactly("Étape");
  }

  @Test
  void failureWhileCreatingMilestonesRollsEverythingBack() throws Exception {
    Objectif objectif =
        new Objectif(
            0,
            alice,
            "Titre",
            null,
            ObjectifType.COURT_TERME,
            TODAY,
            TODAY.plusDays(2).atTime(23, 59),
            ObjectifStatut.EN_COURS,
            3,
            null,
            LocalDateTime.now(),
            LocalDateTime.now());
    Programme programme =
        new Programme(
            0, alice, 0, ProgrammeType.LECTURE, "coran-30", TODAY, 30, LocalDateTime.now());
    List<String> labels = new java.util.ArrayList<>(List.of("Jour 1", "Jour 2"));
    labels.add(null); // violates jalon.libelle NOT NULL after the objective is already inserted

    assertThatThrownBy(() -> programmeDao.create(programme, objective(objectif), labels))
        .isInstanceOf(RuntimeException.class);

    assertThat(count("objectif")).isZero();
    assertThat(count("jalon")).isZero();
    assertThat(count("programme")).isZero();
  }

  private static Objectif objective(Objectif objectif) {
    return objectif;
  }

  @Test
  void markingDaysUpdatesProgressStreakAndCompletesTheObjective() throws Exception {
    Programme programme = startCoran();
    for (int day = 1; day <= 30; day++) service.setDayDone(alice, programme.id(), day, true);

    ProgrammeService.Overview overview = service.overview(alice, programme.id(), LocalDate.now());
    assertThat(overview.complete()).isTrue();
    assertThat(overview.doneDays()).hasSize(30);
    assertThat(overview.streak()).isEqualTo(1); // all milestones were ticked today
    try (Statement statement = connection.createStatement();
        ResultSet rs = statement.executeQuery("SELECT statut FROM objectif")) {
      rs.next();
      assertThat(rs.getString(1)).isEqualTo("ATTEINT");
    }

    service.setDayDone(alice, programme.id(), 12, false);
    assertThat(service.overview(alice, programme.id(), LocalDate.now()).currentDay()).isEqualTo(12);
    try (Statement statement = connection.createStatement();
        ResultSet rs = statement.executeQuery("SELECT statut FROM objectif")) {
      rs.next();
      assertThat(rs.getString(1)).isEqualTo("EN_COURS");
    }
  }

  @Test
  void sessionsAccumulateTimeAndCountTowardTheStreak() {
    Programme programme = startCoran();
    service.recordSession(alice, programme.id(), 1, 25, " premier jour ", TODAY.minusDays(1));
    service.recordSession(alice, programme.id(), 1, 15, null, TODAY);

    ProgrammeService.Overview overview = service.overview(alice, programme.id(), TODAY);
    assertThat(overview.totalMinutes()).isEqualTo(40);
    assertThat(overview.streak()).isEqualTo(2);
    assertThat(programmeDao.findSessions(alice, programme.id()).get(0).note())
        .isEqualTo("premier jour");
  }

  @Test
  void rejectsInvalidDaysMinutesNotesAndPacks() {
    Programme programme = startCoran();
    assertThatThrownBy(() -> service.recordSession(alice, programme.id(), 1, 0, null, TODAY))
        .isInstanceOf(ValidationException.class);
    assertThatThrownBy(() -> service.recordSession(alice, programme.id(), 1, 1441, null, TODAY))
        .isInstanceOf(ValidationException.class);
    assertThatThrownBy(() -> service.recordSession(alice, programme.id(), 31, 5, null, TODAY))
        .isInstanceOf(ValidationException.class);
    assertThatThrownBy(
            () -> service.recordSession(alice, programme.id(), 1, 5, "x".repeat(501), TODAY))
        .isInstanceOf(ValidationException.class);
    assertThatThrownBy(() -> service.setDayDone(alice, programme.id(), 0, true))
        .isInstanceOf(ValidationException.class);
    assertThatThrownBy(() -> service.start(alice, ProgrammeType.LECTURE, "../x", "T", TODAY))
        .isInstanceOf(ValidationException.class);
    assertThatThrownBy(() -> service.start(alice, ProgrammeType.FINANCE, "coran-30", "T", TODAY))
        .isInstanceOf(ValidationException.class);
    assertThatThrownBy(() -> service.start(alice, ProgrammeType.LECTURE, "coran-30", " ", TODAY))
        .isInstanceOf(ValidationException.class);
  }

  @Test
  void customProgrammeRequiresEveryDayToBeExplicitlyDefined() {
    assertThatThrownBy(() -> service.startCustom(alice, "Plan", 2, List.of("One"), TODAY))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("chaque jour");
    assertThatThrownBy(() -> service.startCustom(alice, "Plan", 2, List.of("One", " "), TODAY))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("Chaque jour");
    assertThatThrownBy(() -> service.startCustom(alice, "Plan", 1, List.of("x".repeat(290)), TODAY))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("289 caractères");
  }

  @Test
  void profilesAreIsolatedFromEachOther() throws Exception {
    Programme programme = startCoran();

    assertThat(service.findAll(bob)).isEmpty();
    assertThatThrownBy(() -> service.overview(bob, programme.id(), TODAY))
        .isInstanceOf(ValidationException.class);
    assertThatThrownBy(() -> service.setDayDone(bob, programme.id(), 1, true))
        .isInstanceOf(ValidationException.class);
    assertThatThrownBy(() -> service.recordSession(bob, programme.id(), 1, 5, null, TODAY))
        .isInstanceOf(ValidationException.class);
    assertThat(service.delete(bob, programme.id())).isFalse();
    assertThat(count("programme")).isEqualTo(1);
  }

  @Test
  void deleteRemovesProgrammeSessionsObjectiveAndMilestones() throws Exception {
    Programme programme = startCoran();
    service.recordSession(alice, programme.id(), 1, 10, null, TODAY);

    assertThat(service.delete(alice, programme.id())).isTrue();

    assertThat(count("programme")).isZero();
    assertThat(count("programme_session")).isZero();
    assertThat(count("objectif")).isZero();
    assertThat(count("jalon")).isZero();
  }
}
