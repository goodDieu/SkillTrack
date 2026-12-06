package com.skilltrack.ui;

import com.skilltrack.notification.NotificationDeliveryService;
import com.skilltrack.notification.NotificationSettings;
import com.skilltrack.notification.NotificationSettingsStore;
import java.awt.*;
import java.nio.file.Path;
import java.util.List;
import javax.swing.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class NotificationSettingsPanel extends JPanel {
  private static final Logger LOGGER = LoggerFactory.getLogger(NotificationSettingsPanel.class);
  private final NotificationSettingsStore settingsStore;
  private final NotificationDeliveryService deliveryService = new NotificationDeliveryService();
  private final JCheckBox emailEnabled = new JCheckBox(Messages.get("notification.settings.email"));
  private final JTextField smtpHost = new JTextField(22);
  private final JSpinner smtpPort = new JSpinner(new SpinnerNumberModel(587, 1, 65535, 1));
  private final JTextField smtpUsername = new JTextField(22);
  private final JPasswordField smtpPassword = new JPasswordField(22);
  private final JTextField emailSender = new JTextField(22);
  private final JTextField emailRecipient = new JTextField(22);
  private final JCheckBox smtpSsl = new JCheckBox(Messages.get("notification.settings.ssl"));
  private final JCheckBox telegramEnabled =
      new JCheckBox(Messages.get("notification.settings.telegram"));
  private final JPasswordField telegramToken = new JPasswordField(28);
  private final JTextField telegramChatId = new JTextField(22);
  private final JCheckBox trayEnabled = new JCheckBox(Messages.get("notification.settings.tray"));
  private final JCheckBox journalEnabled =
      new JCheckBox(Messages.get("notification.settings.file"));
  private final JTextField journalPath = new JTextField(32);
  private final InlineMessage status = new InlineMessage();
  private final JButton saveButton = new JButton(Messages.get("notification.settings.save"));
  private final JButton testButton = new JButton(Messages.get("notification.settings.test"));
  private final java.util.List<JPanel> subSections = new java.util.ArrayList<>();

  /** Field labels of every section: they share one column width so the fields line up. */
  private final java.util.List<ColumnLabel> columnLabels = new java.util.ArrayList<>();

  NotificationSettingsPanel() {
    this(new NotificationSettingsStore());
  }

  NotificationSettingsPanel(NotificationSettingsStore settingsStore) {
    this.settingsStore = settingsStore;
    setLayout(new BorderLayout(0, DesignTokens.SPACE_M));
    setOpaque(true);
    setBackground(DesignTokens.surface());
    setBorder(DesignTokens.card(DesignTokens.SPACE_L));

    JLabel title = new JLabel(Messages.get("notification.settings.title"));
    title.setFont(DesignTokens.sectionTitleFont());
    JLabel description = new JLabel(Messages.get("notification.settings.description"));
    description.setForeground(DesignTokens.muted());
    JPanel heading = new JPanel();
    heading.setOpaque(false);
    heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
    heading.add(title);
    heading.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
    heading.add(description);
    add(heading, BorderLayout.NORTH);

    JPanel sections = new JPanel();
    sections.setOpaque(false);
    sections.setLayout(new BoxLayout(sections, BoxLayout.Y_AXIS));
    sections.add(buildEmailSection());
    sections.add(Box.createVerticalStrut(DesignTokens.SPACE_S));
    sections.add(buildTelegramSection());
    sections.add(Box.createVerticalStrut(DesignTokens.SPACE_S));
    sections.add(buildSimpleSection(trayEnabled));
    sections.add(Box.createVerticalStrut(DesignTokens.SPACE_S));
    sections.add(buildJournalSection());
    sections.setAlignmentX(LEFT_ALIGNMENT);
    add(sections, BorderLayout.CENTER);

    JPanel footer = new JPanel(new BorderLayout(8, 8));
    footer.setOpaque(false);
    JPanel buttons = UiComponents.flowRight(8);
    UiComponents.withIcon(
        saveButton, AppIcon.Name.SAVE, Messages.get("notification.settings.save.tooltip"));
    UiComponents.withIcon(
        testButton, AppIcon.Name.REFRESH, Messages.get("notification.settings.test.tooltip"));
    saveButton.addActionListener(event -> saveSettings());
    testButton.addActionListener(event -> saveAndTest());
    buttons.add(saveButton);
    buttons.add(testButton);
    footer.add(InlineMessage.reservedLine(status), BorderLayout.CENTER);
    footer.add(buttons, BorderLayout.SOUTH);
    add(footer, BorderLayout.SOUTH);
    loadSettings();
    status.dismissOn(InlineMessage.inputsOf(sections).toArray(Component[]::new));
  }

  void refreshThemeColors() {
    setBackground(DesignTokens.surface());
    setBorder(DesignTokens.card(DesignTokens.SPACE_L));
    for (JPanel sub : subSections) {
      sub.setBorder(DesignTokens.card(DesignTokens.SPACE_M));
    }
    revalidate();
    repaint();
  }

  private JPanel buildEmailSection() {
    JPanel content = new JPanel(new GridBagLayout());
    addRow(content, 0, Messages.get("notification.settings.smtp.host"), smtpHost);
    addRow(content, 1, Messages.get("notification.settings.smtp.port"), smtpPort);
    addRow(content, 2, Messages.get("notification.settings.smtp.username"), smtpUsername);
    addRow(content, 3, Messages.get("notification.settings.smtp.password"), smtpPassword);
    addRow(content, 4, Messages.get("notification.settings.email.sender"), emailSender);
    addRow(content, 5, Messages.get("notification.settings.email.recipient"), emailRecipient);
    addRow(content, 6, "", smtpSsl);
    return section(emailEnabled, content);
  }

  private JPanel buildTelegramSection() {
    JPanel content = new JPanel(new GridBagLayout());
    addRow(content, 0, Messages.get("notification.settings.telegram.token"), telegramToken);
    addRow(content, 1, Messages.get("notification.settings.telegram.chat"), telegramChatId);
    return section(telegramEnabled, content);
  }

  private JPanel buildJournalSection() {
    JPanel content = new JPanel(new GridBagLayout());
    JPanel pathSelector = new JPanel(new BorderLayout(6, 0));
    pathSelector.setOpaque(false);
    pathSelector.add(journalPath, BorderLayout.CENTER);
    JButton browse = new JButton(Messages.get("notification.settings.choose"));
    browse.addActionListener(event -> chooseJournalPath());
    pathSelector.add(browse, BorderLayout.EAST);
    addRow(content, 0, Messages.get("notification.settings.file.path"), pathSelector);
    return section(journalEnabled, content);
  }

  private JPanel buildSimpleSection(JCheckBox enabled) {
    enabled.setText(Messages.get("notification.settings.tray"));
    JPanel section = section(enabled, new JPanel());
    JLabel note = new JLabel(Messages.get("notification.settings.tray.note"));
    note.setForeground(DesignTokens.muted());
    JPanel content = new JPanel(new BorderLayout());
    content.setOpaque(false);
    content.add(note, BorderLayout.CENTER);
    section.add(content, BorderLayout.CENTER);
    return section;
  }

  private JPanel section(JCheckBox heading, JPanel content) {
    JPanel section = new JPanel(new BorderLayout(6, 6));
    section.setOpaque(false);
    section.setBorder(DesignTokens.card(DesignTokens.SPACE_M));
    subSections.add(section);
    heading.setOpaque(false);
    section.add(heading, BorderLayout.NORTH);
    content.setOpaque(false);
    section.add(content, BorderLayout.CENTER);
    return section;
  }

  private void addRow(JPanel panel, int row, String label, JComponent input) {
    GridBagConstraints labelConstraints = new GridBagConstraints();
    labelConstraints.gridx = 0;
    labelConstraints.gridy = row;
    labelConstraints.anchor = GridBagConstraints.LINE_START;
    labelConstraints.insets = new Insets(3, 0, 3, 12);
    if (!label.isBlank()) {
      JLabel fieldLabel = new ColumnLabel(label);
      fieldLabel.setLabelFor(input);
      panel.add(fieldLabel, labelConstraints);
    }

    GridBagConstraints inputConstraints = new GridBagConstraints();
    inputConstraints.gridx = 1;
    inputConstraints.gridy = row;
    inputConstraints.weightx = 1;
    inputConstraints.fill = GridBagConstraints.HORIZONTAL;
    inputConstraints.anchor = GridBagConstraints.LINE_START;
    inputConstraints.insets = new Insets(3, 0, 3, 0);
    panel.add(input, inputConstraints);
  }

  private void chooseJournalPath() {
    JFileChooser chooser = new JFileChooser();
    chooser.setDialogTitle(Messages.get("notification.settings.file.title"));
    chooser.setSelectedFile(Path.of(journalPath.getText()).toFile());
    if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
      journalPath.setText(chooser.getSelectedFile().toPath().toAbsolutePath().toString());
    }
  }

  private void loadSettings() {
    try {
      NotificationSettings settings = settingsStore.load();
      emailEnabled.setSelected(settings.emailEnabled());
      smtpHost.setText(settings.smtpHost());
      smtpPort.setValue(settings.smtpPort());
      smtpUsername.setText(settings.smtpUsername());
      smtpPassword.setText(settings.smtpPassword());
      emailSender.setText(settings.emailSender());
      emailRecipient.setText(settings.emailRecipient());
      smtpSsl.setSelected(settings.smtpSsl());
      telegramEnabled.setSelected(settings.telegramEnabled());
      telegramToken.setText(settings.telegramToken());
      telegramChatId.setText(settings.telegramChatId());
      trayEnabled.setSelected(settings.trayEnabled());
      journalEnabled.setSelected(settings.journalEnabled());
      journalPath.setText(settings.journalPath().toString());
    } catch (Exception exception) {
      LOGGER.error("Unable to load local notification settings", exception);
      saveButton.setEnabled(false);
      testButton.setEnabled(false);
      status.error(Messages.format("notification.settings.load.error", exception.getMessage()));
    }
  }

  private NotificationSettings currentSettings() {
    return new NotificationSettings(
        emailEnabled.isSelected(),
        smtpHost.getText(),
        (Integer) smtpPort.getValue(),
        smtpUsername.getText(),
        new String(smtpPassword.getPassword()),
        emailSender.getText(),
        emailRecipient.getText(),
        smtpSsl.isSelected(),
        telegramEnabled.isSelected(),
        new String(telegramToken.getPassword()),
        telegramChatId.getText(),
        trayEnabled.isSelected(),
        journalEnabled.isSelected(),
        Path.of(journalPath.getText().trim()));
  }

  private void saveSettings() {
    try {
      validateSettings();
      settingsStore.save(currentSettings());
      status.success(Messages.get("notification.settings.saved"));
    } catch (Exception exception) {
      showError(exception);
    }
  }

  private void saveAndTest() {
    final NotificationSettings settings;
    try {
      validateSettings();
      settings = currentSettings();
      settingsStore.save(settings);
    } catch (Exception exception) {
      showError(exception);
      return;
    }

    saveButton.setEnabled(false);
    testButton.setEnabled(false);
    if (!settings.emailEnabled()
        && !settings.telegramEnabled()
        && !settings.trayEnabled()
        && !settings.journalEnabled()) {
      saveButton.setEnabled(true);
      testButton.setEnabled(true);
      status.info(Messages.get("notification.settings.none"));
      return;
    }
    status.info(Messages.get("notification.settings.sending"));
    SwingWorker<List<NotificationDeliveryService.DeliveryFailure>, Void> worker =
        new SwingWorker<>() {
          @Override
          protected List<NotificationDeliveryService.DeliveryFailure> doInBackground() {
            return deliveryService.deliver(
                Messages.get("notification.settings.test.message"), settings);
          }

          @Override
          protected void done() {
            saveButton.setEnabled(true);
            testButton.setEnabled(true);
            try {
              List<NotificationDeliveryService.DeliveryFailure> failures = get();
              if (failures.isEmpty()) {
                status.success(Messages.get("notification.settings.test.ok"));
              } else {
                status.error(
                    Messages.format(
                        "notification.settings.test.error",
                        failures.stream()
                            .map(failure -> failure.channel() + " : " + failure.message())
                            .collect(java.util.stream.Collectors.joining("\n"))));
              }
            } catch (Exception exception) {
              status.error(
                  Messages.format("notification.settings.test.exception", exception.getMessage()));
            }
          }
        };
    worker.execute();
  }

  private void validateSettings() {
    if (journalPath.getText().isBlank()) {
      throw new InvalidSettings(Messages.get("notification.settings.choose.path"), journalPath);
    }
    if (emailEnabled.isSelected()) {
      if (smtpHost.getText().isBlank()
          || emailSender.getText().isBlank()
          || emailRecipient.getText().isBlank()) {
        throw new InvalidSettings(
            Messages.get("notification.settings.smtp.required"),
            blank(smtpHost),
            blank(emailSender),
            blank(emailRecipient));
      }
      if (!validEmail(emailSender.getText()) || !validEmail(emailRecipient.getText())) {
        throw new InvalidSettings(
            Messages.get("notification.settings.email.invalid"),
            validEmail(emailSender.getText()) ? null : emailSender,
            validEmail(emailRecipient.getText()) ? null : emailRecipient);
      }
      if (smtpUsername.getText().isBlank() != (smtpPassword.getPassword().length == 0)) {
        throw new InvalidSettings(
            Messages.get("notification.settings.smtp.credentials"), smtpUsername, smtpPassword);
      }
    }
    if (telegramEnabled.isSelected()
        && (telegramToken.getPassword().length == 0 || telegramChatId.getText().isBlank())) {
      throw new InvalidSettings(
          Messages.get("notification.settings.telegram.required"),
          telegramToken.getPassword().length == 0 ? telegramToken : null,
          blank(telegramChatId));
    }
  }

  private boolean validEmail(String value) {
    return value.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
  }

  private void showError(Exception exception) {
    if (exception instanceof InvalidSettings invalid) {
      status.error(invalid.getMessage(), invalid.fields);
      // The fields may be scrolled out of view above the buttons: bring the first one back.
      if (invalid.fields.length > 0 && invalid.fields[0] != null) {
        JComponent first = invalid.fields[0];
        // After the message has been laid out, otherwise the viewport ignores the request.
        javax.swing.SwingUtilities.invokeLater(() ->
            javax.swing.SwingUtilities.invokeLater(() -> {
              // JTextField.scrollRectToVisible scrolls its own text, not the screen: ask the
              // container holding the field.
              if (first.getParent() instanceof JComponent holder) {
                holder.scrollRectToVisible(first.getBounds());
              }
              first.requestFocusInWindow();
            }));
      }
    } else {
      status.error(exception.getMessage());
    }
  }

  private static JComponent blank(JTextField field) {
    return field.getText().isBlank() ? field : null;
  }

  /** A settings error that knows which fields to outline. */
  private static final class InvalidSettings extends IllegalArgumentException {
    private final transient JComponent[] fields;

    InvalidSettings(String message, JComponent... fields) {
      super(message);
      this.fields = fields;
    }
  }

  /** Widest label of all sections, so e-mail, Telegram and journal fields start at one x. */
  int labelColumnWidth() {
    int width = 0;
    for (ColumnLabel label : columnLabels) width = Math.max(width, label.naturalWidth());
    return width;
  }

  /** A field label as wide as the widest label of the panel. */
  private final class ColumnLabel extends JLabel {
    ColumnLabel(String text) {
      super(text);
      columnLabels.add(this);
    }

    int naturalWidth() {
      return super.getPreferredSize().width;
    }

    @Override
    public Dimension getPreferredSize() {
      Dimension size = super.getPreferredSize();
      return new Dimension(Math.max(size.width, labelColumnWidth()), size.height);
    }

    @Override
    public Dimension getMinimumSize() {
      return getPreferredSize();
    }
  }
}
