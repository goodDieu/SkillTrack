package com.skilltrack.ui;

import com.skilltrack.config.AppPaths;
import com.skilltrack.config.DatabaseManager;
import com.skilltrack.service.BackupService;
import com.skilltrack.service.DatabaseExportService;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.io.File;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;

public final class SettingsPanel extends JPanel {
  private final UiComponents.InlineMessage statusMessage = new UiComponents.InlineMessage();
  private final BackupService backupService = new BackupService(AppPaths.databaseFile());
  private final DatabaseManager databaseManager;
  private final DefaultListModel<BackupEntry> backups = new DefaultListModel<>();
  private final JList<BackupEntry> backupList = new JList<>(backups);
  private final JPanel themeCard = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
  private final JPanel languageCard = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
  private final JPanel backupCard = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
  private NotificationSettingsPanel notificationSettings;
  private JScrollPane backupListScroll;
  private JScrollPane settingsScroll;

  public SettingsPanel(
      Consumer<Boolean> setDarkTheme,
      DatabaseManager databaseManager,
      Consumer<String> onLanguageChanged) {
    this.databaseManager = databaseManager;
    setLayout(new BorderLayout(0, DesignTokens.SPACE_L));
    setOpaque(false);
    JPanel headings = new JPanel();
    headings.setOpaque(false);
    headings.setLayout(new BoxLayout(headings, BoxLayout.Y_AXIS));
    JLabel title = new JLabel(Messages.get("settings.title"));
    title.setFont(DesignTokens.pageTitleFont());
    JLabel subtitle = new JLabel(Messages.get("settings.subtitle"));
    subtitle.setForeground(DesignTokens.muted());
    headings.add(title);
    headings.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
    headings.add(subtitle);
    JPanel pageTop = new JPanel(new BorderLayout(0, DesignTokens.SPACE_S));
    pageTop.setOpaque(false);
    pageTop.add(headings, BorderLayout.NORTH);
    pageTop.add(statusMessage, BorderLayout.SOUTH);
    add(pageTop, BorderLayout.NORTH);

    themeCard.setBackground(AppThemePalette.currentPalette().surface());
    themeCard.setBorder(cardBorder());
    JPanel themeCopy = new JPanel();
    themeCopy.setOpaque(false);
    themeCopy.setLayout(new BoxLayout(themeCopy, BoxLayout.Y_AXIS));
    JLabel themeTitle = new JLabel(Messages.get("settings.appearance"));
    themeTitle.setFont(DesignTokens.sectionTitleFont());
    JLabel themeDescription = new JLabel(Messages.get("settings.appearance.description"));
    themeDescription.setForeground(DesignTokens.muted());
    themeCopy.add(themeTitle);
    themeCopy.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
    themeCopy.add(themeDescription);
    JPanel themeActions = new JPanel(new FlowLayout(FlowLayout.LEFT, DesignTokens.SPACE_S, 0));
    themeActions.setOpaque(false);
    JButton light = new JButton(Messages.get("settings.light"));
    UiComponents.withIcon(light, AppIcon.Name.SUN, Messages.get("settings.activate.light"));
    light.addActionListener(event -> setDarkTheme.accept(false));
    JButton dark = new JButton(Messages.get("settings.dark"));
    UiComponents.withIcon(dark, AppIcon.Name.MOON, Messages.get("settings.activate.dark"));
    dark.addActionListener(event -> setDarkTheme.accept(true));
    themeActions.add(light);
    themeActions.add(dark);
    themeCard.add(themeCopy, BorderLayout.NORTH);
    themeCard.add(themeActions, BorderLayout.SOUTH);

    languageCard.setBackground(AppThemePalette.currentPalette().surface());
    languageCard.setBorder(cardBorder());
    JPanel languageCopy = new JPanel();
    languageCopy.setOpaque(false);
    languageCopy.setLayout(new BoxLayout(languageCopy, BoxLayout.Y_AXIS));
    JLabel languageTitle = new JLabel(Messages.get("settings.language"));
    languageTitle.setFont(DesignTokens.sectionTitleFont());
    JLabel languageDescription = new JLabel(Messages.get("settings.language.description"));
    languageDescription.setForeground(DesignTokens.muted());
    languageCopy.add(languageTitle);
    languageCopy.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
    languageCopy.add(languageDescription);
    JComboBox<LanguageOption> language =
        new JComboBox<>(
            new LanguageOption[] {
              new LanguageOption("fr", "Français"), new LanguageOption("en", "English")
            });
    language.setSelectedIndex("en".equals(Messages.locale().getLanguage()) ? 1 : 0);
    language.addActionListener(event -> {
      LanguageOption selected = (LanguageOption) language.getSelectedItem();
      if (selected == null || selected.code().equals(Messages.locale().getLanguage())) return;
      Messages.setLanguage(selected.code());
      onLanguageChanged.accept(selected.code());
    });
    JPanel languageAction = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    languageAction.setOpaque(false);
    languageAction.add(language);
    languageCard.add(languageCopy, BorderLayout.NORTH);
    languageCard.add(languageAction, BorderLayout.SOUTH);

    backupCard.setBackground(AppThemePalette.currentPalette().surface());
    backupCard.setBorder(cardBorder());
    JPanel backupHeader = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
    backupHeader.setOpaque(false);
    JPanel backupCopy = new JPanel();
    backupCopy.setOpaque(false);
    backupCopy.setLayout(new BoxLayout(backupCopy, BoxLayout.Y_AXIS));
    JLabel backupTitle = new JLabel(Messages.get("settings.backups"));
    backupTitle.setFont(DesignTokens.sectionTitleFont());
    JTextArea backupDescription =
        new JTextArea(
            Messages.format(
                "settings.backups.description", AppPaths.dataDirectory().resolve("backups")));
    backupDescription.setColumns(52);
    backupDescription.setRows(2);
    backupDescription.setEditable(false);
    backupDescription.setLineWrap(true);
    backupDescription.setWrapStyleWord(true);
    backupDescription.setFocusable(false);
    backupDescription.setOpaque(false);
    backupDescription.setBorder(BorderFactory.createEmptyBorder());
    backupDescription.setForeground(DesignTokens.muted());
    backupCopy.add(backupTitle);
    backupCopy.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
    backupCopy.add(backupDescription);
    JButton createBackup = new JButton(Messages.get("settings.backup.create"));
    UiComponents.withIcon(
        createBackup, AppIcon.Name.SAVE, Messages.get("settings.backup.create.tooltip"));
    createBackup.addActionListener(event -> createBackup(createBackup));
    JButton restoreBackup = new JButton(Messages.get("settings.backup.restore"));
    UiComponents.withIcon(
        restoreBackup, AppIcon.Name.RESTORE, Messages.get("settings.backup.restore.tooltip"));
    restoreBackup.addActionListener(event -> restoreSelected(restoreBackup));
    JButton exportJson = new JButton(Messages.get("settings.export"));
    UiComponents.withIcon(exportJson, AppIcon.Name.EXPORT, Messages.get("settings.export"));
    exportJson.addActionListener(event -> exportJson(exportJson));
    JPanel backupActions = new JPanel(new FlowLayout(FlowLayout.LEFT, DesignTokens.SPACE_S, 0));
    backupActions.setOpaque(false);
    UiComponents.primary(createBackup);
    backupActions.add(createBackup);
    backupActions.add(restoreBackup);
    backupActions.add(exportJson);
    backupHeader.add(backupCopy, BorderLayout.NORTH);
    backupHeader.add(backupActions, BorderLayout.SOUTH);
    backupList.setVisibleRowCount(4);
    backupList.getAccessibleContext().setAccessibleName(Messages.get("settings.backups.available"));
    backupCard.add(backupHeader, BorderLayout.NORTH);
    backupListScroll = new JScrollPane(backupList);
    backupListScroll.setBorder(DesignTokens.outline());
    backupCard.add(backupListScroll, BorderLayout.CENTER);

    JPanel body = new SettingsContentPanel();
    body.setOpaque(false);
    body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
    themeCard.setAlignmentX(LEFT_ALIGNMENT);
    setFullWidth(themeCard);
    languageCard.setAlignmentX(LEFT_ALIGNMENT);
    setFullWidth(languageCard);
    notificationSettings = new NotificationSettingsPanel();
    notificationSettings.setAlignmentX(LEFT_ALIGNMENT);
    setFullWidth(notificationSettings);
    backupCard.setAlignmentX(LEFT_ALIGNMENT);
    setFullWidth(backupCard);
    body.add(themeCard);
    body.add(Box.createVerticalStrut(DesignTokens.SPACE_M));
    body.add(languageCard);
    body.add(Box.createVerticalStrut(DesignTokens.SPACE_M));
    body.add(notificationSettings);
    body.add(Box.createVerticalStrut(DesignTokens.SPACE_M));
    body.add(backupCard);
    settingsScroll = new JScrollPane(body);
    settingsScroll.setBorder(BorderFactory.createEmptyBorder());
    settingsScroll.setOpaque(false);
    settingsScroll.getViewport().setOpaque(false);
    settingsScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    settingsScroll.getVerticalScrollBar().setUnitIncrement(18);
    add(settingsScroll, BorderLayout.CENTER);
    addComponentListener(
        new ComponentAdapter() {
          @Override
          public void componentShown(ComponentEvent event) {
            SwingUtilities.invokeLater(() -> {
              if (SettingsPanel.this.isShowing()) {
                settingsScroll.getViewport().setViewPosition(new Point(0, 0));
              }
            });
          }
        });
    refreshBackups();
  }

  private void createBackup(JButton button) {
    button.setEnabled(false);
    SwingWorker<Path, Void> worker =
        new SwingWorker<>() {
          @Override
          protected Path doInBackground() {
            return databaseManager.createBackup();
          }

          @Override
          protected void done() {
            button.setEnabled(true);
            try {
              Path path = get();
              refreshBackups();
              statusMessage.success(
                  Messages.format("settings.backup.created", path.getFileName()));
            } catch (Exception exception) {
              showError(Messages.get("settings.backup.create.error"), rootCause(exception));
            }
          }
        };
    worker.execute();
  }

  private void refreshBackups() {
    SwingWorker<List<BackupEntry>, Void> worker =
        new SwingWorker<>() {
          @Override
          protected List<BackupEntry> doInBackground() throws Exception {
            List<BackupEntry> entries = new java.util.ArrayList<>();
            for (Path path : backupService.backups()) {
              entries.add(new BackupEntry(path, java.nio.file.Files.size(path)));
            }
            return entries;
          }

          @Override
          protected void done() {
            try {
              backups.clear();
              for (BackupEntry backup : get()) {
                backups.addElement(backup);
              }
            } catch (Exception exception) {
              showError(Messages.get("settings.backups.load.error"), rootCause(exception));
            }
          }
        };
    worker.execute();
  }

  void refreshThemeColors() {
    Color surface = AppThemePalette.currentPalette().surface();
    themeCard.setBackground(surface);
    themeCard.setBorder(cardBorder());
    languageCard.setBackground(surface);
    languageCard.setBorder(cardBorder());
    backupCard.setBackground(surface);
    backupCard.setBorder(cardBorder());
    if (backupListScroll != null) {
      backupListScroll.setBorder(DesignTokens.outline());
    }
    if (notificationSettings != null) {
      notificationSettings.refreshThemeColors();
    }
    revalidate();
    repaint();
  }

  private javax.swing.border.Border cardBorder() {
    return DesignTokens.card(DesignTokens.SPACE_L);
  }

  private void setFullWidth(JComponent component) {
    Dimension preferred = component.getPreferredSize();
    component.setMaximumSize(new Dimension(Integer.MAX_VALUE, preferred.height));
  }

  private static final class SettingsContentPanel extends JPanel implements Scrollable {
    @Override
    public Dimension getPreferredScrollableViewportSize() {
      return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
      return 18;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
      return Math.max(visibleRect.height - 18, 18);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
      return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
      return false;
    }
  }

  private Throwable rootCause(Throwable exception) {
    Throwable current = exception;
    while (current.getCause() != null) current = current.getCause();
    return current;
  }

  private void showError(String title, Throwable exception) {
    statusMessage.error(Messages.format("common.error.details", title, exception.getMessage()));
  }

  private void restoreSelected(JButton button) {
    BackupEntry selected = backupList.getSelectedValue();
    if (selected == null) {
      statusMessage.info(Messages.get("settings.backup.select"));
      return;
    }
    if (JOptionPane.showConfirmDialog(
            this,
            Messages.get("settings.backup.restore.confirm"),
            Messages.get("settings.backup.restore.prepare"),
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE)
        != JOptionPane.YES_OPTION) return;
    button.setEnabled(false);
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        databaseManager.scheduleRestore(selected.path());
        return null;
      }

      @Override
      protected void done() {
        button.setEnabled(true);
        setCursor(Cursor.getDefaultCursor());
        try {
          get();
          statusMessage.success(Messages.get("settings.backup.restore.scheduled"));
        } catch (Exception exception) {
          showError(Messages.get("settings.backup.restore.error"), rootCause(exception));
        }
      }
    }.execute();
  }

  private void exportJson(JButton button) {
    JFileChooser chooser = new JFileChooser();
    chooser.setDialogTitle(Messages.get("settings.export.title"));
    chooser.setSelectedFile(new File("skilltrack-export.json"));
    if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
    Path destination = chooser.getSelectedFile().toPath();
    button.setEnabled(false);
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() throws Exception {
        try (Connection connection = databaseManager.openConnection()) {
          new DatabaseExportService().export(connection, destination);
        }
        return null;
      }

      @Override
      protected void done() {
        button.setEnabled(true);
        setCursor(Cursor.getDefaultCursor());
        try {
          get();
          statusMessage.success(Messages.get("settings.export.success"));
        } catch (Exception exception) {
          showError(Messages.get("settings.export.error"), rootCause(exception));
        }
      }
    }.execute();
  }

  private record BackupEntry(Path path, long sizeBytes) {
    @Override
    public String toString() {
      return Messages.format(
          "settings.backup.entry",
          path.getFileName(),
          Messages.format("settings.backup.size", sizeBytes / 1_048_576.0));
    }
  }

  private record LanguageOption(String code, String label) {
    @Override
    public String toString() {
      return label;
    }
  }
}
