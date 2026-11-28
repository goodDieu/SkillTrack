package com.skilltrack.ui;

import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

final class DialogFocus {
  private DialogFocus() {}

  static void bringToFrontOnShow(Window window) {
    window.addWindowListener(
        new WindowAdapter() {
          @Override
          public void windowOpened(WindowEvent event) {
            window.toFront();
            window.requestFocus();
          }
        });
  }
}
