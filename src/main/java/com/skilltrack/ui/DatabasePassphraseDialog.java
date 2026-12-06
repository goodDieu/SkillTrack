package com.skilltrack.ui;

import com.skilltrack.config.AppPaths;
import com.skilltrack.config.DatabaseEncryption;
import java.awt.BorderLayout;
import java.awt.Dialog;
import java.awt.Dimension;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;

public final class DatabasePassphraseDialog {
  private DatabasePassphraseDialog() {}

  public static char[] request() {
    Path database = AppPaths.databaseFile();
    Path pendingRestore = database.resolveSibling(database.getFileName() + ".restore-pending");
    boolean setup = !isEncrypted(database) && !isEncrypted(pendingRestore) && !hasEncryptedBackup();
    while (true) {
      JPasswordField passphrase = new JPasswordField(24);
      JPanel panel = new JPanel();
      panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
      JTextArea explanation =
          new JTextArea(
              Messages.get(setup ? "database.key.create" : "database.key.unlock"),
              setup ? 5 : 4,
              48);
      explanation.setLineWrap(true);
      explanation.setWrapStyleWord(true);
      explanation.setEditable(false);
      explanation.setFocusable(false);
      explanation.setOpaque(false);
      explanation.setFont(DesignTokens.bodyFont());
      explanation.setForeground(DesignTokens.text());
      explanation.setAlignmentX(JLabel.LEFT_ALIGNMENT);
      panel.add(explanation);
      panel.add(Box.createVerticalStrut(DesignTokens.SPACE_M));
      JLabel passphraseLabel = new JLabel(Messages.get("database.key.label"));
      passphraseLabel.setLabelFor(passphrase);
      passphraseLabel.setAlignmentX(JLabel.LEFT_ALIGNMENT);
      panel.add(passphraseLabel);
      panel.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
      passphrase.setPreferredSize(new Dimension(380, 38));
      passphrase.setMinimumSize(new Dimension(280, 38));
      passphrase.getAccessibleContext().setAccessibleName(Messages.get("database.key.label"));
      panel.add(passphraseInput(passphrase));
      JPasswordField confirmation = null;
      if (setup) {
        panel.add(Box.createVerticalStrut(DesignTokens.SPACE_M));
        confirmation = new JPasswordField(24);
        confirmation.setPreferredSize(new Dimension(380, 38));
        confirmation.setMinimumSize(new Dimension(280, 38));
        JLabel confirmationLabel = new JLabel(Messages.get("database.key.confirm"));
        confirmationLabel.setLabelFor(confirmation);
        confirmationLabel.setAlignmentX(JLabel.LEFT_ALIGNMENT);
        panel.add(confirmationLabel);
        panel.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
        confirmation.getAccessibleContext().setAccessibleName(Messages.get("database.key.confirm"));
        panel.add(passphraseInput(confirmation));
      }
      int choice = showDialog(panel, JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
      char[] value = passphrase.getPassword();
      passphrase.setText("");
      if (confirmation != null) {
        char[] repeated = confirmation.getPassword();
        confirmation.setText("");
        if (choice == JOptionPane.OK_OPTION && !Arrays.equals(value, repeated)) {
          Arrays.fill(value, '\0');
          Arrays.fill(repeated, '\0');
          showDialog(
              Messages.get("database.key.mismatch"),
              JOptionPane.DEFAULT_OPTION,
              JOptionPane.ERROR_MESSAGE);
          continue;
        }
        Arrays.fill(repeated, '\0');
      }
      if (choice != JOptionPane.OK_OPTION) {
        Arrays.fill(value, '\0');
        return null;
      }
      try {
        DatabaseEncryption.validatePassphrase(value);
        return value;
      } catch (IllegalArgumentException exception) {
        Arrays.fill(value, '\0');
        showDialog(
            Messages.get("database.key.too.short"),
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.ERROR_MESSAGE);
      }
    }
  }

  private static JPanel passphraseInput(JPasswordField field) {
    JPanel input = new JPanel(new BorderLayout());
    input.add(field, BorderLayout.CENTER);
    // Inside the field, like on the sign-in screen, not next to it.
    field.putClientProperty(
        "JTextField.trailingComponent",
        PasswordVisibilityControl.attach(field, "database.key.show", "database.key.hide"));
    input.setAlignmentX(JLabel.LEFT_ALIGNMENT);
    input.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
    return input;
  }

  public static boolean retryAfterFailure() {
    return showDialog(
            Messages.get("database.key.retry"),
            JOptionPane.YES_NO_OPTION,
            JOptionPane.ERROR_MESSAGE)
        == JOptionPane.YES_OPTION;
  }

  private static int showDialog(Object message, int optionType, int messageType) {
    JOptionPane optionPane = new JOptionPane(message, messageType, optionType);
    JDialog dialog = optionPane.createDialog(Messages.get("database.key.title"));
    dialog.setIconImages(AppLogo.createWindowIcons());
    dialog.setModalityType(Dialog.ModalityType.APPLICATION_MODAL);
    dialog.setResizable(true);
    DialogFocus.bringToFrontOnShow(dialog);
    dialog.setVisible(true);
    Object value = optionPane.getValue();
    dialog.dispose();
    return value instanceof Integer selected ? selected : JOptionPane.CLOSED_OPTION;
  }

  private static boolean isPlaintext(Path database) {
    try {
      return DatabaseEncryption.isPlaintextDatabase(database);
    } catch (java.io.IOException exception) {
      throw new IllegalStateException("Cannot inspect the SkillTrack database", exception);
    }
  }

  private static boolean isEncrypted(Path database) {
    return Files.exists(database) && !isPlaintext(database);
  }

  private static boolean hasEncryptedBackup() {
    Path backupDirectory = AppPaths.dataDirectory().resolve("backups");
    if (!Files.isDirectory(backupDirectory)) return false;
    try (var backups = Files.list(backupDirectory)) {
      for (Path backup : backups.filter(path -> path.toString().endsWith(".db")).toList()) {
        if (isEncrypted(backup)) return true;
      }
    } catch (java.io.IOException exception) {
      throw new IllegalStateException("Cannot inspect SkillTrack backups", exception);
    }
    return false;
  }
}
