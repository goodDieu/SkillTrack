package com.skilltrack.service;

import com.skilltrack.model.Jalon;
import java.util.List;

public final class ProgressionCalculator {
  private ProgressionCalculator() {}

  public static double milestoneProgress(List<Jalon> jalons) {
    if (jalons == null || jalons.isEmpty()) return 0;
    long done = jalons.stream().filter(Jalon::fait).count();
    return 100.0 * done / jalons.size();
  }

  public static double weightedGlobalProgress(List<WeightedProgress> values) {
    if (values == null || values.isEmpty()) return 0;
    double weightTotal = values.stream().mapToInt(WeightedProgress::priority).sum();
    if (weightTotal == 0) return 0;
    return values.stream().mapToDouble(v -> v.progress() * v.priority()).sum() / weightTotal;
  }

  public static double resolutionRate(long resolved, long total) {
    return total == 0 ? 0 : 100.0 * resolved / total;
  }

  public static double weeklyVelocity(long resolvedInWeek, int elapsedWeeks) {
    return elapsedWeeks == 0 ? resolvedInWeek : (double) resolvedInWeek / elapsedWeeks;
  }

  public record WeightedProgress(double progress, int priority) {}
}
