package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;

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
  }

  @Test
  void calculatesResolutionRateAndVelocity() {
    assertThat(ProgressionCalculator.resolutionRate(3, 4)).isEqualTo(75.0);
    assertThat(ProgressionCalculator.weeklyVelocity(6, 2)).isEqualTo(3.0);
  }
}
