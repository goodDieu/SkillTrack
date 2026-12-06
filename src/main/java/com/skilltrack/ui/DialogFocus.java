package com.skilltrack.ui;

import java.awt.Component;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.function.Supplier;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;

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

  /**
   * Gives the keyboard focus to {@code target} each time {@code form} is displayed, for instance in
   * a JOptionPane whose default button would otherwise take it. Typing then goes to the field.
   */
  static void focusWhenShown(JComponent form, Supplier<? extends Component> target) {
    form.addAncestorListener(
        new AncestorListener() {
          @Override
          public void ancestorAdded(AncestorEvent event) {
            SwingUtilities.invokeLater(() -> {
              Component component = target.get();
              if (component != null) component.requestFocusInWindow();
            });
          }

          @Override
          public void ancestorRemoved(AncestorEvent event) {}

          @Override
          public void ancestorMoved(AncestorEvent event) {}
        });
  }
}
