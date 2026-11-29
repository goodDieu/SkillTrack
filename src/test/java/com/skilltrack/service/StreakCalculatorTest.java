package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StreakCalculatorTest {
  private static final LocalDate TODAY = LocalDate.of(2026, 3, 10);

  @Test
  void emptyActivityHasNoStreak() {
    assertThat(StreakCalculator.currentStreak(Set.of(), TODAY, 0)).isZero();
    assertThat(StreakCalculator.longestStreak(Set.of())).isZero();
  }

  @Test
  void countsConsecutiveDaysEndingToday() {
    Set<LocalDate> days = Set.of(TODAY, TODAY.minusDays(1), TODAY.minusDays(2));
    assertThat(StreakCalculator.currentStreak(days, TODAY, 0)).isEqualTo(3);
  }

  @Test
  void todayStillOpenKeepsYesterdaysStreakAlive() {
    Set<LocalDate> days = Set.of(TODAY.minusDays(1), TODAY.minusDays(2));
    assertThat(StreakCalculator.currentStreak(days, TODAY, 0)).isEqualTo(2);
  }

  @Test
  void aMissedDayBreaksAStrictStreak() {
    Set<LocalDate> days = Set.of(TODAY, TODAY.minusDays(2), TODAY.minusDays(3));
    assertThat(StreakCalculator.currentStreak(days, TODAY, 0)).isEqualTo(1);
  }

  @Test
  void graceBridgesGapsUpToItsSizeOnly() {
    Set<LocalDate> oneGap = Set.of(TODAY, TODAY.minusDays(2), TODAY.minusDays(3));
    assertThat(StreakCalculator.currentStreak(oneGap, TODAY, 1)).isEqualTo(3);
    Set<LocalDate> twoGap = Set.of(TODAY, TODAY.minusDays(3), TODAY.minusDays(4));
    assertThat(StreakCalculator.currentStreak(twoGap, TODAY, 1)).isEqualTo(1);
  }

  @Test
  void yesterdayOlderThanTodayAndGraceExpiredIsZero() {
    Set<LocalDate> days = Set.of(TODAY.minusDays(5));
    assertThat(StreakCalculator.currentStreak(days, TODAY, 1)).isZero();
  }

  @Test
  void streakCrossesWeekMonthAndYearBoundaries() {
    LocalDate newYear = LocalDate.of(2026, 1, 2);
    Set<LocalDate> days =
        Set.of(
            LocalDate.of(2025, 12, 30),
            LocalDate.of(2025, 12, 31),
            LocalDate.of(2026, 1, 1),
            newYear);
    assertThat(StreakCalculator.currentStreak(days, newYear, 0)).isEqualTo(4);
  }

  @Test
  void longestStreakFindsTheBestRun() {
    Set<LocalDate> days =
        Set.of(
            TODAY,
            TODAY.minusDays(1),
            TODAY.minusDays(10),
            TODAY.minusDays(11),
            TODAY.minusDays(12),
            TODAY.minusDays(13));
    assertThat(StreakCalculator.longestStreak(days)).isEqualTo(4);
  }
}
