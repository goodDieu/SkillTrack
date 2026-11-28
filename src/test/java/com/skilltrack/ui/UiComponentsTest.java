package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Cursor;
import java.awt.event.MouseAdapter;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import org.junit.jupiter.api.Test;

class UiComponentsTest {
  @Test
  void globalCursorInstallerCoversControlsAddedAfterStartup() {
    UiComponents.installInteractiveCursors();
    JPanel root = new JPanel();
    JButton button = new JButton("Action");

    root.add(button);

    assertHandCursor(button);
  }

  @Test
  void assignsHandCursorToInteractiveComponentsIncludingLaterChildren() {
    JPanel root = new JPanel();
    JButton existingButton = new JButton("Action");
    JLabel clickableLabel = new JLabel("Link");
    clickableLabel.addMouseListener(new MouseAdapter() {});
    JTextField textField = new JTextField();
    root.add(existingButton);
    root.add(clickableLabel);
    root.add(textField);

    UiComponents.installInteractiveCursors(root);

    assertHandCursor(existingButton);
    assertHandCursor(clickableLabel);
    assertThat(textField.getCursor().getType()).isNotEqualTo(Cursor.HAND_CURSOR);

    JPanel addedLater = new JPanel();
    root.add(addedLater);
    JButton addedButton = new JButton("Later");
    addedLater.add(addedButton);

    assertHandCursor(addedButton);
  }

  private void assertHandCursor(java.awt.Component component) {
    assertThat(component.getCursor().getType()).isEqualTo(Cursor.HAND_CURSOR);
  }
}
