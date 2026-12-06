package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BusyButtonTest {
  @Test
  void showsProgressAndCannotBePressedTwice() {
    BusyButton button = new BusyButton("Enregistrer", "Enregistrement…");

    button.setBusy(true);
    assertThat(button.getText()).isEqualTo("Enregistrement…");
    assertThat(button.isEnabled()).isFalse();
    assertThat(button.isBusy()).isTrue();

    button.setBusy(false);
    assertThat(button.getText()).isEqualTo("Enregistrer");
    assertThat(button.isEnabled()).isTrue();
    assertThat(button.getAccessibleContext().getAccessibleName()).isEqualTo("Enregistrer");
  }

  @Test
  void keepsTheSameWidthWhileBusy() {
    BusyButton button = new BusyButton("Enregistrer", "Enregistrement…");
    int idle = button.getPreferredSize().width;
    button.setBusy(true);
    assertThat(button.getPreferredSize().width).isEqualTo(idle);
  }
}
