package com.skilltrack.dao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import com.skilltrack.model.Demarche;
import com.skilltrack.model.DemarcheResultat;
import com.skilltrack.model.Jalon;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.model.ObjectifType;
import com.skilltrack.service.DefiService;
import com.skilltrack.service.DemarcheService;
import com.skilltrack.service.ObjectifService;
import com.skilltrack.util.ValidationException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Sprint2BatchQueriesTest {
  @TempDir Path tempDir;

  @Test
  void enforcesTopThreeFocusCapAutoReleasesOnResolveAndLoadsBatchDashboardData() throws Exception {
    String url = "jdbc:sqlite:" + tempDir.resolve("sprint2.db").toAbsolutePath();
    Flyway.configure().dataSource(url, "", "").locations("classpath:db/migration").load().migrate();

    try (Connection connection = DriverManager.getConnection(url)) {
      connection.setAutoCommit(false);
      DefiDaoJdbc defiDao = new DefiDaoJdbc(connection);
      DefiService defiService = new DefiService(defiDao);
      DemarcheService demarcheService = new DemarcheService(new DemarcheDaoJdbc(connection));
      ObjectifService objectifService = new ObjectifService(new ObjectifDaoJdbc(connection));

      long userId = 1L;
      LocalDateTime now = LocalDateTime.now();
      Defi d1 =
          defiService.create(
              Defi.builder().userId(userId).titre("Tâche 1").statut(DefiStatut.OUVERT).build());
      Defi d2 =
          defiService.create(
              Defi.builder().userId(userId).titre("Tâche 2").statut(DefiStatut.EN_COURS).build());
      Defi d3 =
          defiService.create(
              Defi.builder().userId(userId).titre("Tâche 3").statut(DefiStatut.OUVERT).build());
      Defi d4 =
          defiService.create(
              Defi.builder().userId(userId).titre("Tâche 4").statut(DefiStatut.OUVERT).build());

      defiService.setFocus(userId, d1.id(), true);
      defiService.setFocus(userId, d2.id(), true);
      defiService.setFocus(userId, d3.id(), true);
      assertThat(defiService.findFocusedIds(userId))
          .containsExactlyInAnyOrder(d1.id(), d2.id(), d3.id());

      // 4th active focus must fail with a clear validation error
      assertThatThrownBy(() -> defiService.setFocus(userId, d4.id(), true))
          .isInstanceOf(ValidationException.class)
          .hasMessageContaining("Maximum 3");

      // Kanban move OUVERT -> EN_COURS works smoothly
      Defi moved = defiService.moveToStatus(userId, d1.id(), DefiStatut.EN_COURS);
      assertThat(moved.statut()).isEqualTo(DefiStatut.EN_COURS);

      // Logging steps and resolving frees a Focus slot automatically
      demarcheService.create(
          userId,
          new Demarche(
              0, d1.id(), "Première passe", now.minusDays(1), DemarcheResultat.PARTIEL, "", 25));
      demarcheService.create(
          userId,
          new Demarche(0, d1.id(), "Terminé proprement", now, DemarcheResultat.SUCCÈS, "", 35));
      Defi resolved = defiService.moveToStatus(userId, d1.id(), DefiStatut.RÉSOLU);
      assertThat(resolved.statut()).isEqualTo(DefiStatut.RÉSOLU);
      assertThat(defiService.findFocusedIds(userId)).doesNotContain(d1.id());

      // Now d4 can take the freed Focus slot
      defiService.setFocus(userId, d4.id(), true);
      assertThat(defiService.findFocusedIds(userId))
          .containsExactlyInAnyOrder(d2.id(), d3.id(), d4.id());

      // Batch step minutes & date range queries
      Map<Long, Integer> minutesByDefi = demarcheService.sumMinutesByDefi(userId);
      assertThat(minutesByDefi).containsEntry(d1.id(), 60);
      List<Demarche> inRange =
          demarcheService.findByUserInRange(
              userId, LocalDate.now().minusDays(2), LocalDate.now().plusDays(1));
      assertThat(inRange).hasSize(2);

      // Batch milestones for user
      Objectif obj =
          objectifService.create(
              new Objectif(
                  0,
                  userId,
                  "Objectif Sprint 2",
                  "",
                  ObjectifType.COURT_TERME,
                  LocalDate.now(),
                  LocalDateTime.now().plusDays(14),
                  ObjectifStatut.EN_COURS,
                  5,
                  null,
                  now,
                  now));
      Jalon m1 = objectifService.addMilestone(userId, obj.id(), "Jalon A");
      objectifService.addMilestone(userId, obj.id(), "Jalon B");
      objectifService.setMilestoneDone(userId, m1.id(), true);

      Map<Long, List<Jalon>> grouped = objectifService.findMilestonesForUser(userId);
      assertThat(grouped).containsKey(obj.id());
      assertThat(grouped.get(obj.id())).hasSize(2);
      assertThat(grouped.get(obj.id()).get(0).fait()).isTrue();
    }
  }
}
