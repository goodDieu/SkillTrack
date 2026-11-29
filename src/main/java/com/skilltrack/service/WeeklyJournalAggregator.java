package com.skilltrack.service;

import com.skilltrack.model.Defi;
import com.skilltrack.model.Demarche;
import com.skilltrack.model.Jalon;
import com.skilltrack.model.Objectif;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure domain aggregator powering the Dashboard Weekly Activity Journal across a 7-day Monday to
 * Sunday window.
 */
public final class WeeklyJournalAggregator {
  private WeeklyJournalAggregator() {}

  public static LocalDate mondayOf(LocalDate date) {
    LocalDate safe = date == null ? LocalDate.now() : date;
    return safe.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
  }

  public static WeeklySummary aggregate(
      LocalDate weekMonday,
      List<Defi> challenges,
      List<Demarche> stepsInWeek,
      List<Objectif> objectives,
      Map<Long, List<Jalon>> milestonesByObjective) {
    LocalDate monday = mondayOf(weekMonday);
    LocalDate sunday = monday.plusDays(6);

    Map<Long, String> challengeTitles = new HashMap<>();
    if (challenges != null) {
      for (Defi defi : challenges) {
        challengeTitles.put(defi.id(), defi.titre());
      }
    }
    Map<Long, String> objectiveTitles = new HashMap<>();
    if (objectives != null) {
      for (Objectif objectif : objectives) {
        objectiveTitles.put(objectif.id(), objectif.titre());
      }
    }

    Map<LocalDate, DayBucket> buckets = new HashMap<>();
    for (int i = 0; i < 7; i++) {
      LocalDate day = monday.plusDays(i);
      buckets.put(day, new DayBucket(day));
    }

    if (challenges != null) {
      for (Defi defi : challenges) {
        defi.dateResolution()
            .map(java.time.LocalDateTime::toLocalDate)
            .filter(d -> !d.isBefore(monday) && !d.isAfter(sunday))
            .ifPresent(
                day -> {
                  DayBucket bucket = buckets.get(day);
                  if (bucket != null) {
                    bucket.resolvedCount++;
                    bucket.items.add(
                        new ActivityItem(
                            ActivityKind.CHALLENGE_RESOLVED,
                            defi.titre(),
                            defi.categorie() == null ? "" : defi.categorie(),
                            null));
                  }
                });
      }
    }

    if (stepsInWeek != null) {
      for (Demarche step : stepsInWeek) {
        if (step.date() == null) continue;
        LocalDate day = step.date().toLocalDate();
        DayBucket bucket = buckets.get(day);
        if (bucket != null) {
          int mins = step.tempsPasseMin() == null ? 0 : Math.max(0, step.tempsPasseMin());
          bucket.totalMinutes += mins;
          String parentTitle = challengeTitles.getOrDefault(step.defiId(), "");
          bucket.items.add(
              new ActivityItem(
                  ActivityKind.STEP_LOGGED,
                  step.description(),
                  parentTitle,
                  mins > 0 ? mins : null));
        }
      }
    }

    if (milestonesByObjective != null) {
      for (var entry : milestonesByObjective.entrySet()) {
        String objectiveTitle = objectiveTitles.getOrDefault(entry.getKey(), "");
        for (Jalon milestone : entry.getValue()) {
          if (!milestone.fait()) continue;
          milestone
              .dateFait()
              .filter(d -> !d.isBefore(monday) && !d.isAfter(sunday))
              .ifPresent(
                  day -> {
                    DayBucket bucket = buckets.get(day);
                    if (bucket != null) {
                      bucket.milestonesDoneCount++;
                      bucket.items.add(
                          new ActivityItem(
                              ActivityKind.MILESTONE_DONE,
                              milestone.libelle(),
                              objectiveTitle,
                              null));
                    }
                  });
        }
      }
    }

    List<DayEntry> days = new ArrayList<>(7);
    int totalResolved = 0;
    int totalMilestones = 0;
    int totalMinutes = 0;
    int activeDays = 0;
    for (int i = 0; i < 7; i++) {
      DayBucket b = buckets.get(monday.plusDays(i));
      totalResolved += b.resolvedCount;
      totalMilestones += b.milestonesDoneCount;
      totalMinutes += b.totalMinutes;
      if (!b.items.isEmpty()) activeDays++;
      days.add(
          new DayEntry(
              b.date,
              b.resolvedCount,
              b.milestonesDoneCount,
              b.totalMinutes,
              List.copyOf(b.items)));
    }

    return new WeeklySummary(
        monday,
        sunday,
        List.copyOf(days),
        totalResolved,
        totalMilestones,
        totalMinutes,
        activeDays);
  }

  public static String formatMinutes(int minutes) {
    if (minutes <= 0) return "0 min";
    int hours = minutes / 60;
    int rem = minutes % 60;
    if (hours == 0) return rem + " min";
    if (rem == 0) return hours + "h";
    return hours + "h " + String.format("%02d", rem);
  }

  public enum ActivityKind {
    CHALLENGE_RESOLVED,
    STEP_LOGGED,
    MILESTONE_DONE
  }

  public record ActivityItem(
      ActivityKind kind, String title, String context, Integer minutesSpent) {}

  public record DayEntry(
      LocalDate date,
      int resolvedCount,
      int milestonesDoneCount,
      int totalMinutes,
      List<ActivityItem> items) {
    public int activityCount() {
      return items.size();
    }
  }

  public record WeeklySummary(
      LocalDate weekStart,
      LocalDate weekEnd,
      List<DayEntry> days,
      int totalCompletedChallenges,
      int totalCompletedMilestones,
      int totalMinutes,
      int activeDaysCount) {}

  private static final class DayBucket {
    final LocalDate date;
    final List<ActivityItem> items = new ArrayList<>();
    int resolvedCount;
    int milestonesDoneCount;
    int totalMinutes;

    DayBucket(LocalDate date) {
      this.date = date;
    }
  }
}
