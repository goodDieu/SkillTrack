package com.skilltrack.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import java.awt.datatransfer.StringSelection;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.Timer;

/** Shows a recovery code once, with a copy button. The code is never stored in clear text. */
final class RecoveryCodeDialog {
  private RecoveryCodeDialog() {}

  static void show(Component parent, String code) {
    JTextField field = new JTextField(code, 26);
    field.setEditable(false);
    field.setFont(new Font(Font.MONOSPACED, Font.BOLD, DesignTokens.SIZE_SECTION_TITLE));
    field.setHorizontalAlignment(SwingConstants.CENTER);
    field.addFocusListener(
        new FocusAdapter() {
          @Override
          public void focusGained(FocusEvent event) {
            field.selectAll();
          }
        });

    JButton copyButton = new JButton(Messages.get("auth.recovery.copy"));
    UiComponents.withIcon(copyButton, AppIcon.Name.COPY, Messages.get("auth.recovery.copy"));
    copyButton.addActionListener(event -> {
      java.awt.Toolkit.getDefaultToolkit()
          .getSystemClipboard()
          .setContents(new StringSelection(code), null);
      copyButton.setText(Messages.get("auth.recovery.copied"));
      copyButton.setIcon(new AppIcon(AppIcon.Name.CHECK, DesignTokens.ICON_SIZE));
      Timer resetTimer =
          new Timer(
              2000,
              ignored -> {
                copyButton.setText(Messages.get("auth.recovery.copy"));
                copyButton.setIcon(new AppIcon(AppIcon.Name.COPY, DesignTokens.ICON_SIZE));
              });
      resetTimer.setRepeats(false);
      resetTimer.start();
    });

    JPanel codeRow = new JPanel(new BorderLayout(DesignTokens.SPACE_S, 0));
    codeRow.setOpaque(false);
    codeRow.add(field, BorderLayout.CENTER);
    codeRow.add(copyButton, BorderLayout.EAST);

    JPanel content = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
    content.setBorder(BorderFactory.createEmptyBorder(0, 0, DesignTokens.SPACE_S, 0));
    content.add(UiComponents.wrappingText(Messages.get("auth.recovery.notice"), 52));
    content.add(codeRow, BorderLayout.SOUTH);
    JOptionPane.showMessageDialog(
        parent, content, Messages.get("auth.field.recovery"), JOptionPane.PLAIN_MESSAGE);
  }
}
