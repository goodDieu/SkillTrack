package com.skilltrack.service;

import java.time.LocalDate;
import java.util.Set;

/** Pure streak computation: consecutive days with activity, with an optional gap tolerance. */
public final class StreakCalculator {
  private StreakCalculator() {}

  /**
   * Current streak in active days ending at {@code today}.
   *
   * <p>Today is still open: if it has no activity yet the streak is counted from yesterday instead
   * of being reset. {@code graceDays} is the number of consecutive inactive days that may be
   * bridged without breaking the streak (0 = strict).
   */
  public static int currentStreak(Set<LocalDate> activeDates, LocalDate today, int graceDays) {
    if (activeDates == null || activeDates.isEmpty()) return 0;
    if (graceDays < 0) throw new IllegalArgumentException("graceDays must not be negative");
    LocalDate earliest = activeDates.stream().min(LocalDate::compareTo).orElseThrow();
    LocalDate cursor = activeDates.contains(today) ? today : today.minusDays(1);
    int streak = 0;
    int missed = 0;
    while (!cursor.isBefore(earliest)) {
      if (activeDates.contains(cursor)) {
        streak++;
        missed = 0;
      } else if (++missed > graceDays) {
        break;
      }
      cursor = cursor.minusDays(1);
    }
    return streak;
  }

  /** Longest run of consecutive active days ever recorded (strict, no tolerance). */
  public static int longestStreak(Set<LocalDate> activeDates) {
    if (activeDates == null || activeDates.isEmpty()) return 0;
    int best = 0;
    for (LocalDate date : activeDates) {
      if (activeDates.contains(date.minusDays(1))) continue;
      int length = 0;
      for (LocalDate d = date; activeDates.contains(d); d = d.plusDays(1)) length++;
      best = Math.max(best, length);
    }
    return best;
  }
}
