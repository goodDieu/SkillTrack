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
    double weightTotal = 0;
    double weightedSum = 0;
    for (WeightedProgress value : values) {
      if (value == null) continue;
      if (value.priority() < 0)
        throw new IllegalArgumentException("Priority must not be negative");
      weightTotal += value.priority();
      weightedSum += value.progress() * value.priority();
    }
    if (weightTotal == 0) return 0;
    return weightedSum / weightTotal;
  }

  public static double resolutionRate(long resolved, long total) {
    if (resolved < 0 || total < 0)
      throw new IllegalArgumentException("Challenge counts must not be negative");
    return total == 0 ? 0 : 100.0 * resolved / total;
  }

  public static double weeklyVelocity(long resolvedInWeek, int elapsedWeeks) {
    if (resolvedInWeek < 0 || elapsedWeeks < 0)
      throw new IllegalArgumentException("Velocity arguments must not be negative");
    return elapsedWeeks == 0 ? resolvedInWeek : (double) resolvedInWeek / elapsedWeeks;
  }

  public record WeightedProgress(double progress, int priority) {}
}
