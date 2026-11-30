package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skilltrack.model.Jalon;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ProgressionCalculatorTest {
  @Test
  void calculatesMilestoneProgress() {
    Jalon one = new Jalon(1, 1, "A", true, Optional.empty(), 1);
    Jalon two = new Jalon(2, 1, "B", false, Optional.empty(), 2);
    assertThat(ProgressionCalculator.milestoneProgress(List.of(one, two))).isEqualTo(50.0);
    assertThat(ProgressionCalculator.milestoneProgress(List.of())).isEqualTo(0.0);
  }

  @Test
  void calculatesWeightedGlobalProgressAndRejectsNegativePriority() {
    var items =
        List.of(
            new ProgressionCalculator.WeightedProgress(100.0, 3),
            new ProgressionCalculator.WeightedProgress(20.0, 1));
    assertThat(ProgressionCalculator.weightedGlobalProgress(items)).isEqualTo(80.0);
    assertThat(ProgressionCalculator.weightedGlobalProgress(List.of())).isEqualTo(0.0);
    assertThatThrownBy(
            () ->
                ProgressionCalculator.weightedGlobalProgress(
                    List.of(new ProgressionCalculator.WeightedProgress(50.0, -1))))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void calculatesResolutionRateAndVelocityAndRejectsNegativeArguments() {
    assertThat(ProgressionCalculator.resolutionRate(3, 4)).isEqualTo(75.0);
    assertThat(ProgressionCalculator.resolutionRate(0, 0)).isEqualTo(0.0);
    assertThat(ProgressionCalculator.weeklyVelocity(6, 2)).isEqualTo(3.0);
    assertThatThrownBy(() -> ProgressionCalculator.resolutionRate(-1, 4))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> ProgressionCalculator.weeklyVelocity(6, -1))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
