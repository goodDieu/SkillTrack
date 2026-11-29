package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ReadingPlanTest {
  @Test
  void newTestamentHas260ChaptersSpreadOver30DaysWithoutGapOrOverlap() {
    ReadingPlan plan = ReadingPlan.load("bible-essentiel-30");
    assertThat(plan.totalChapters()).isEqualTo(260);
    assertThat(plan.durationDays()).isEqualTo(30);
    int sum = 0;
    for (int day = 1; day <= 30; day++) {
      int chapters = plan.chaptersForDay(day);
      assertThat(chapters).isBetween(8, 9);
      sum += chapters;
    }
    assertThat(sum).isEqualTo(260);
    assertThat(plan.readingForDay(1)).startsWith("Matthieu 1–");
    assertThat(plan.readingForDay(30)).endsWith("–22");
  }

  @Test
  void wholeBibleHas1189ChaptersAndEveryChapterIsReadExactlyOnce() {
    ReadingPlan plan = ReadingPlan.load("bible-integral-30");
    assertThat(plan.totalChapters()).isEqualTo(1189);
    int sum = 0;
    for (int day = 1; day <= 30; day++) sum += plan.chaptersForDay(day);
    assertThat(sum).isEqualTo(1189);
    assertThat(plan.readingForDay(1)).startsWith("Genèse 1–");
    assertThat(plan.readingForDay(30)).endsWith("–22");
  }

  @Test
  void quranHasThirtyJuzWithContiguousBounds() {
    ReadingPlan plan = ReadingPlan.load("coran-30");
    assertThat(plan.durationDays()).isEqualTo(30);
    assertThat(plan.readingForDay(1)).isEqualTo("Juz' 1 (1:1 – 2:141)");
    assertThat(plan.readingForDay(30)).isEqualTo("Juz' 30 (78:1 – 114:6)");
    for (int day = 1; day <= 30; day++) {
      assertThat(plan.readingForDay(day)).startsWith("Juz' " + day + " (");
    }
  }

  @Test
  void everyReadingLabelFitsTheMilestoneLimit() {
    for (String id : new String[] {"bible-essentiel-30", "bible-integral-30", "coran-30"}) {
      ReadingPlan plan = ReadingPlan.load(id);
      for (int day = 1; day <= plan.durationDays(); day++) {
        assertThat(("Jour " + day + " : " + plan.readingForDay(day)).length()).isLessThanOrEqualTo(300);
      }
    }
  }

  @Test
  void missedDaysAreCarriedOverNotLost() {
    ReadingPlan plan = ReadingPlan.load("coran-30");
    LocalDate start = LocalDate.of(2026, 3, 1);
    assertThat(plan.currentDay(Set.of())).isEqualTo(1);
    assertThat(plan.currentDay(Set.of(1, 2))).isEqualTo(3);
    // Day 1 done, day 2 skipped, day 3 done: the reader still owes day 2.
    assertThat(plan.currentDay(Set.of(1, 3))).isEqualTo(2);
    assertThat(plan.daysBehind(start, LocalDate.of(2026, 3, 5), Set.of(1, 2))).isEqualTo(2);
    assertThat(plan.daysBehind(start, LocalDate.of(2026, 3, 3), Set.of(1, 2))).isZero();
    assertThat(plan.daysBehind(start, LocalDate.of(2026, 4, 20), Set.of(1))).isEqualTo(28);
  }

  @Test
  void completedPlanStaysOnLastDayAndIsNeverBehind() {
    ReadingPlan plan = ReadingPlan.load("coran-30");
    Set<Integer> all = new java.util.HashSet<>();
    for (int d = 1; d <= 30; d++) all.add(d);
    assertThat(plan.isComplete(all)).isTrue();
    assertThat(plan.currentDay(all)).isEqualTo(30);
    assertThat(plan.daysBehind(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 1), all)).isZero();
  }

  @Test
  void rejectsPathTraversalAndUnknownPackIds() {
    assertThatThrownBy(() -> ReadingPlan.load("../messages_en"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> ReadingPlan.load("..\\x"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> ReadingPlan.load("does-not-exist"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> ReadingPlan.load(null)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void rejectsMalformedPacks() {
    assertThatThrownBy(
            () -> new ReadingPlan(new ReadingPlan.Pack("x-1", 30, java.util.List.of(), null)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () ->
                new ReadingPlan(
                    new ReadingPlan.Pack(
                        "x-1", 31, java.util.List.of(new ReadingPlan.Unit("Jude", 30)), null)))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
