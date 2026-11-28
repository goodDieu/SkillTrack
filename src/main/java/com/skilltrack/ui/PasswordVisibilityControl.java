package com.skilltrack.ui;

import javax.swing.JButton;
import javax.swing.JPasswordField;

final class PasswordVisibilityControl {
  private PasswordVisibilityControl() {}

  static JButton attach(JPasswordField field) {
    return attach(field, "password.show", "password.hide");
  }

  static JButton attach(JPasswordField field, String showKey, String hideKey) {
    char echoChar = field.getEchoChar();
    JButton button = new JButton(new AppIcon(AppIcon.Name.EYE, 18));
    button.setToolTipText(Messages.get(showKey));
    button.getAccessibleContext().setAccessibleName(Messages.get(showKey));
    button.setFocusable(true);
    button.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 8, 0, 8));
    button.setContentAreaFilled(false);
    button.addActionListener(event -> {
      boolean hidden = field.getEchoChar() != 0;
      field.setEchoChar(hidden ? (char) 0 : echoChar);
      button.setIcon(new AppIcon(hidden ? AppIcon.Name.EYE_OFF : AppIcon.Name.EYE, 18));
      String description = Messages.get(hidden ? hideKey : showKey);
      button.setToolTipText(description);
      button.getAccessibleContext().setAccessibleName(description);
      field.requestFocusInWindow();
    });
    return button;
  }
}
