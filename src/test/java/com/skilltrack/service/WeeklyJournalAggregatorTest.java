package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import com.skilltrack.model.Demarche;
import com.skilltrack.model.DemarcheResultat;
import com.skilltrack.model.Jalon;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.model.ObjectifType;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class WeeklyJournalAggregatorTest {
  @Test
  void mondayOfAlwaysReturnsPreviousOrSameMonday() {
    LocalDate wednesday = LocalDate.of(2026, 11, 25);
    LocalDate monday = WeeklyJournalAggregator.mondayOf(wednesday);
    assertThat(monday.getDayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
    assertThat(monday).isEqualTo(LocalDate.of(2026, 11, 23));
    assertThat(WeeklyJournalAggregator.mondayOf(monday)).isEqualTo(monday);
  }

  @Test
  void aggregatesSevenDayWindowAndExcludesOutOfRangeItems() {
    LocalDate monday = LocalDate.of(2026, 11, 23);
    LocalDate wednesday = LocalDate.of(2026, 11, 25);
    LocalDate previousSunday = LocalDate.of(2026, 11, 22);

    Defi inWeek =
        Defi.builder()
            .id(10)
            .userId(1)
            .titre("Implémenter Kanban")
            .categorie("UI")
            .statut(DefiStatut.RÉSOLU)
            .difficulte(3)
            .dateCreation(monday.atStartOfDay())
            .dateResolution(wednesday.atTime(14, 0))
            .dateMaj(wednesday.atTime(14, 0))
            .build();
    Defi outsideWeek =
        Defi.builder()
            .id(11)
            .userId(1)
            .titre("Ancien défi")
            .statut(DefiStatut.RÉSOLU)
            .difficulte(1)
            .dateCreation(previousSunday.atStartOfDay())
            .dateResolution(previousSunday.atTime(18, 0))
            .dateMaj(previousSunday.atTime(18, 0))
            .build();

    Demarche step1 =
        new Demarche(
            1, 10, "Prototypage DnD", wednesday.atTime(10, 0), DemarcheResultat.PARTIEL, "", 45);
    Demarche step2 =
        new Demarche(
            2, 10, "Validation finale", wednesday.atTime(13, 30), DemarcheResultat.SUCCÈS, "", 35);

    Objectif obj =
        new Objectif(
            5,
            1,
            "Maîtriser Java 25",
            "",
            ObjectifType.MOYEN_TERME,
            monday.minusWeeks(2),
            monday.plusWeeks(4).atStartOfDay(),
            ObjectifStatut.EN_COURS,
            4,
            null,
            monday.minusWeeks(2).atStartOfDay(),
            wednesday.atStartOfDay());
    Jalon doneInWeek = new Jalon(1, 5, "Lire JEP 485", true, Optional.of(monday), 1);
    Jalon doneOutside = new Jalon(2, 5, "Ancien jalon", true, Optional.of(previousSunday), 2);
    Jalon notDone = new Jalon(3, 5, "Pas encore", false, Optional.empty(), 3);

    WeeklyJournalAggregator.WeeklySummary summary =
        WeeklyJournalAggregator.aggregate(
            monday,
            List.of(inWeek, outsideWeek),
            List.of(step1, step2),
            List.of(obj),
            Map.of(5L, List.of(doneInWeek, doneOutside, notDone)));

    assertThat(summary.days()).hasSize(7);
    assertThat(summary.totalCompletedChallenges()).isEqualTo(1);
    assertThat(summary.totalCompletedMilestones()).isEqualTo(1);
    assertThat(summary.totalMinutes()).isEqualTo(80);
    assertThat(summary.activeDaysCount()).isEqualTo(2);

    WeeklyJournalAggregator.DayEntry monEntry = summary.days().get(0);
    assertThat(monEntry.milestonesDoneCount()).isEqualTo(1);
    assertThat(monEntry.items()).hasSize(1);

    WeeklyJournalAggregator.DayEntry wedEntry = summary.days().get(2);
    assertThat(wedEntry.resolvedCount()).isEqualTo(1);
    assertThat(wedEntry.totalMinutes()).isEqualTo(80);
    assertThat(wedEntry.items()).hasSize(3);
  }

  @Test
  void formatsMinutesCleanly() {
    assertThat(WeeklyJournalAggregator.formatMinutes(0)).isEqualTo("0 min");
    assertThat(WeeklyJournalAggregator.formatMinutes(45)).isEqualTo("45 min");
    assertThat(WeeklyJournalAggregator.formatMinutes(60)).isEqualTo("1h");
    assertThat(WeeklyJournalAggregator.formatMinutes(80)).isEqualTo("1h 20");
  }
}
