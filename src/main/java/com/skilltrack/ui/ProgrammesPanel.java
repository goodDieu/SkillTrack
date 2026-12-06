package com.skilltrack.ui;

import com.skilltrack.controller.AppController;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.Programme;
import com.skilltrack.service.ProgrammeService;
import com.skilltrack.service.UtilisateurService;
import java.awt.*;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.swing.*;

/** User-defined daily programmes. All database access runs off the EDT in {@link SwingWorker}s. */
public final class ProgrammesPanel extends JPanel {
  private record Loaded(
      List<Programme> programmes,
      Map<Long, String> titlesByObjective,
      ProgrammeService.Overview overview) {}

  private final AppController controller;
  private final UtilisateurService utilisateurService;
  private final JButton createButton = new JButton(Messages.get("programme.create.action"));
  private final JTextField programmeTitleField = new JTextField(28);
  private final JTextField programmeDurationField = new JTextField(6);
  private final JTextArea programmePlanField = new JTextArea(5, 48);
  private final JComboBox<ProgrammeItem> programmeCombo = new JComboBox<>();
  private final JLabel statsLabel = new JLabel(" ");
  private final JLabel behindLabel = new JLabel(" ");
  private final JLabel readingTitle = new JLabel(" ");
  private final JTextArea readingText = new JTextArea(3, 40);
  private final JPanel daysGrid = new JPanel(new GridLayout(0, 10, 6, 6));
  private final JButton markButton = new JButton();
  private final JButton timerButton = new JButton(Messages.get("programme.timer.start"));
  private final JLabel timerLabel = new JLabel(Messages.get("programme.timer.idle"));
  private final JTextField noteField = new JTextField(30);
  private final JButton editButton = new JButton(Messages.get("programme.edit"));
  private final JButton deleteButton = new JButton(Messages.get("programme.delete"));
  private final JLabel emptyLabel = new JLabel(Messages.get("programme.none"));
  private final Timer ticker = new Timer(1000, event -> tick());
  private ProgrammeService.Overview overview;
  private JPanel creatorCard;
  private final InlineMessage statusMessage = new InlineMessage();
  private final InlineMessage formMessage = new InlineMessage();
  private int selectedDay = 1;
  private int elapsedSeconds;
  private boolean updatingCombo;
  private SwingWorker<Loaded, Void> activeLoad;

  public ProgrammesPanel(AppController controller, UtilisateurService utilisateurService) {
    this.controller = Objects.requireNonNull(controller);
    this.utilisateurService = Objects.requireNonNull(utilisateurService);
    setLayout(new BorderLayout(0, DesignTokens.SPACE_L));
    setOpaque(false);

    JLabel title = new JLabel(Messages.get("programme.title"));
    title.setFont(DesignTokens.pageTitleFont());
    title.setAlignmentX(Component.LEFT_ALIGNMENT);
    JTextArea subtitle = new JTextArea(Messages.get("programme.subtitle"));
    styleWrapped(subtitle);
    subtitle.setForeground(DesignTokens.muted());
    subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
    JPanel header = new JPanel();
    header.setOpaque(false);
    header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
    header.add(title);
    header.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
    header.add(subtitle);
    header.add(Box.createVerticalStrut(DesignTokens.SPACE_S));
    statusMessage.setAlignmentX(Component.LEFT_ALIGNMENT);
    header.add(statusMessage);
    add(header, BorderLayout.NORTH);

    JPanel body = new JPanel();
    body.setOpaque(false);
    body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
    body.add(buildCreator());
    body.add(Box.createVerticalStrut(DesignTokens.SPACE_L));
    body.add(buildDetail());
    JScrollPane scroll = new JScrollPane(body);
    scroll.setBorder(BorderFactory.createEmptyBorder());
    scroll.setOpaque(false);
    scroll.getViewport().setOpaque(false);
    scroll.getVerticalScrollBar().setUnitIncrement(16);
    add(scroll, BorderLayout.CENTER);
    InlineMessage.exclusive(statusMessage, formMessage);
    statusMessage.dismissOn(programmeCombo, noteField);
    renderEmpty();
  }

  private JPanel buildCreator() {
    JPanel section = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
    section.setOpaque(false);
    section.setAlignmentX(Component.LEFT_ALIGNMENT);
    JLabel heading = new JLabel(Messages.get("programme.create.title"));
    heading.setFont(DesignTokens.sectionTitleFont());
    section.add(heading, BorderLayout.NORTH);

    JPanel form = new JPanel(new GridBagLayout());
    form.setOpaque(false);
    GridBagConstraints constraints = new GridBagConstraints();
    constraints.insets = new Insets(0, 0, DesignTokens.SPACE_S, DesignTokens.SPACE_M);
    constraints.anchor = GridBagConstraints.WEST;
    constraints.fill = GridBagConstraints.HORIZONTAL;
    constraints.gridx = 0;
    constraints.gridy = 0;
    form.add(new JLabel(Messages.get("programme.create.name")), constraints);
    constraints.gridx = 1;
    constraints.weightx = 1;
    form.add(programmeTitleField, constraints);
    constraints.gridx = 2;
    constraints.weightx = 0;
    form.add(new JLabel(Messages.get("programme.create.duration")), constraints);
    constraints.gridx = 3;
    form.add(programmeDurationField, constraints);

    constraints.gridx = 0;
    constraints.gridy = 1;
    constraints.gridwidth = 4;
    constraints.weightx = 1;
    form.add(new JLabel(Messages.get("programme.create.plan")), constraints);
    constraints.gridy = 2;
    constraints.weighty = 1;
    constraints.fill = GridBagConstraints.BOTH;
    programmePlanField.setLineWrap(true);
    programmePlanField.setWrapStyleWord(true);
    programmePlanField.setToolTipText(Messages.get("programme.create.plan.hint"));
    programmePlanField
        .getAccessibleContext()
        .setAccessibleName(Messages.get("programme.create.plan"));
    JScrollPane planScroll = new JScrollPane(programmePlanField);
    planScroll.setPreferredSize(new Dimension(560, 110));
    form.add(planScroll, constraints);

    UiComponents.withIcon(createButton, AppIcon.Name.PLUS, Messages.get("programme.create.action"));
    UiComponents.primary(createButton);
    createButton.addActionListener(event -> createCustomProgramme());
    JPanel actions = UiComponents.flowLeft(0);
    actions.add(createButton);
    JPanel footer = new JPanel(new BorderLayout(0, DesignTokens.SPACE_XS));
    footer.setOpaque(false);
    footer.add(formMessage, BorderLayout.NORTH);
    footer.add(actions, BorderLayout.SOUTH);
    programmeTitleField
        .getAccessibleContext()
        .setAccessibleName(Messages.get("programme.create.name"));
    programmeDurationField
        .getAccessibleContext()
        .setAccessibleName(Messages.get("programme.create.duration"));
    formMessage.dismissOn(programmeTitleField, programmeDurationField, programmePlanField);

    creatorCard = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
    creatorCard.setOpaque(true);
    creatorCard.setBorder(DesignTokens.card(DesignTokens.SPACE_L));
    creatorCard.add(form, BorderLayout.CENTER);
    creatorCard.add(footer, BorderLayout.SOUTH);
    section.add(creatorCard, BorderLayout.CENTER);
    refreshThemeColors();
    return section;
  }

  public void refreshThemeColors() {
    if (creatorCard != null) {
      creatorCard.setBackground(DesignTokens.surface());
      creatorCard.setBorder(DesignTokens.card(DesignTokens.SPACE_L));
    }
  }

  private void createCustomProgramme() {
    String title = programmeTitleField.getText();
    if (title.isBlank()) {
      formMessage.error(Messages.get("programme.create.title.required"), programmeTitleField);
      programmeTitleField.requestFocusInWindow();
      return;
    }
    int duration;
    try {
      duration = Integer.parseInt(programmeDurationField.getText().trim());
    } catch (NumberFormatException exception) {
      duration = 0;
    }
    if (duration < 1 || duration > 366) {
      formMessage.error(Messages.get("programme.create.duration.invalid"), programmeDurationField);
      programmeDurationField.requestFocusInWindow();
      return;
    }
    List<String> dailyPlan = planLines(programmePlanField.getText());
    if (dailyPlan.size() != duration) {
      formMessage.error(
          Messages.format("programme.create.plan.count", dailyPlan.size(), duration),
          programmePlanField);
      programmePlanField.requestFocusInWindow();
      return;
    }
    int days = duration;
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    createButton.setEnabled(false);
    new SwingWorker<Programme, Void>() {
      @Override
      protected Programme doInBackground() {
        return controller
            .programmeService()
            .startCustom(currentUserId(), title, days, dailyPlan, LocalDate.now());
      }

      @Override
      protected void done() {
        setCursor(Cursor.getDefaultCursor());
        createButton.setEnabled(true);
        try {
          Programme created = get();
          programmeTitleField.setText("");
          programmeDurationField.setText("");
          programmePlanField.setText("");
          formMessage.success(Messages.format("programme.create.success", title.trim()));
          load(created.id());
        } catch (Exception exception) {
          formMessage.error(details(Messages.get("programme.error.start"), exception));
        }
      }
    }.execute();
  }

  /** One step per non-empty line; trailing blank lines are ignored. */
  static List<String> planLines(String text) {
    String raw = text == null ? "" : text.stripTrailing();
    return raw.isEmpty() ? List.of() : Arrays.asList(raw.split("\\R", -1));
  }

  private JPanel buildDetail() {
    JPanel section = new JPanel();
    section.setOpaque(false);
    section.setLayout(new BoxLayout(section, BoxLayout.Y_AXIS));
    section.setAlignmentX(Component.LEFT_ALIGNMENT);

    JLabel mine = new JLabel(Messages.get("programme.mine"));
    mine.setFont(DesignTokens.sectionTitleFont());
    JPanel top = UiComponents.flowLeft(DesignTokens.SPACE_S);
    programmeCombo.getAccessibleContext().setAccessibleName(Messages.get("programme.mine"));
    programmeCombo.addActionListener(event -> {
      if (updatingCombo) return;
      ProgrammeItem item = (ProgrammeItem) programmeCombo.getSelectedItem();
      if (item != null) load(item.programme().id());
    });
    UiComponents.withIcon(editButton, AppIcon.Name.EDIT, Messages.get("programme.edit"));
    editButton.addActionListener(event -> editSelected());
    UiComponents.withIcon(deleteButton, AppIcon.Name.DELETE, Messages.get("programme.delete"));
    deleteButton.addActionListener(event -> deleteSelected());
    top.add(mine);
    top.add(programmeCombo);
    top.add(editButton);
    top.add(deleteButton);

    emptyLabel.setForeground(DesignTokens.muted());
    statsLabel.setFont(DesignTokens.bodyStrongFont());
    readingTitle.setFont(DesignTokens.sectionTitleFont());
    styleWrapped(readingText);
    readingText.setFont(DesignTokens.bodyFont());
    daysGrid.setOpaque(false);

    UiComponents.primary(markButton);
    markButton.addActionListener(event -> toggleSelectedDay());
    timerButton.addActionListener(event -> toggleTimer());
    timerLabel.setFont(DesignTokens.sectionTitleFont());
    noteField.putClientProperty("JTextField.placeholderText", Messages.get("programme.note"));
    noteField.getAccessibleContext().setAccessibleName(Messages.get("programme.note"));
    JPanel timerRow = UiComponents.flowLeft(DesignTokens.SPACE_S);
    timerRow.add(timerLabel);
    timerRow.add(timerButton);
    timerRow.add(noteField);
    timerRow.add(markButton);

    for (JComponent c :
        new JComponent[] {
          mine,
          top,
          emptyLabel,
          statsLabel,
          behindLabel,
          daysGrid,
          readingTitle,
          readingText,
          timerRow
        }) {
      c.setAlignmentX(Component.LEFT_ALIGNMENT);
    }
    section.add(top);
    section.add(Box.createVerticalStrut(8));
    section.add(emptyLabel);
    section.add(statsLabel);
    section.add(behindLabel);
    section.add(Box.createVerticalStrut(8));
    section.add(daysGrid);
    section.add(Box.createVerticalStrut(12));
    section.add(readingTitle);
    section.add(readingText);
    section.add(Box.createVerticalStrut(8));
    section.add(timerRow);
    return section;
  }

  private static void styleWrapped(JTextArea area) {
    area.setEditable(false);
    area.setFocusable(false);
    area.setLineWrap(true);
    area.setWrapStyleWord(true);
    area.setOpaque(false);
    area.setBorder(null);
  }

  /** Reloads the list and the selected programme (called when the screen is shown). */
  public void refresh() {
    ProgrammeItem item = (ProgrammeItem) programmeCombo.getSelectedItem();
    load(item == null ? null : item.programme().id());
  }

  private void load(Long preferredId) {
    if (activeLoad != null && !activeLoad.isDone()) activeLoad.cancel(true);
    SwingWorker<Loaded, Void> worker =
        new SwingWorker<>() {
          @Override
          protected Loaded doInBackground() {
            long userId = currentUserId();
            List<Programme> programmes = controller.programmeService().findAll(userId);
            if (programmes.isEmpty()) return new Loaded(programmes, Map.of(), null);
            Map<Long, String> titlesByObjective =
                controller.objectifService().findAll(userId).stream()
                    .collect(
                        java.util.stream.Collectors.toMap(
                            Objectif::id, Objectif::titre, (first, ignored) -> first));
            Programme chosen =
                programmes.stream()
                    .filter(p -> preferredId != null && p.id() == preferredId)
                    .findFirst()
                    .orElse(programmes.get(0));
            return new Loaded(
                programmes,
                titlesByObjective,
                controller.programmeService().overview(userId, chosen.id(), LocalDate.now()));
          }

          @Override
          protected void done() {
            if (isCancelled() || activeLoad != this) return;
            try {
              apply(get());
              statusMessage.clearError();
            } catch (Exception exception) {
              showError(Messages.get("programme.error.load"), exception);
            }
          }
        };
    activeLoad = worker;
    worker.execute();
  }

  private void apply(Loaded loaded) {
    updatingCombo = true;
    try {
      programmeCombo.removeAllItems();
      for (Programme programme : loaded.programmes()) {
        programmeCombo.addItem(
            new ProgrammeItem(
                programme,
                loaded
                    .titlesByObjective()
                    .getOrDefault(programme.objectifId(), Messages.get("programme.untitled"))));
      }
      if (loaded.overview() != null) {
        for (int i = 0; i < programmeCombo.getItemCount(); i++) {
          if (programmeCombo.getItemAt(i).programme().id() == loaded.overview().programme().id()) {
            programmeCombo.setSelectedIndex(i);
          }
        }
      }
    } finally {
      updatingCombo = false;
    }
    if (loaded.overview() == null) {
      renderEmpty();
      return;
    }
    boolean sameProgramme =
        overview != null
            && overview.programme().id() == loaded.overview().programme().id()
            && selectedDay >= 1;
    overview = loaded.overview();
    if (!sameProgramme) selectedDay = overview.currentDay();
    renderOverview();
  }

  private void renderEmpty() {
    stopTimerQuietly();
    overview = null;
    emptyLabel.setVisible(true);
    programmeCombo.setVisible(false);
    editButton.setVisible(false);
    deleteButton.setVisible(false);
    for (JComponent c :
        new JComponent[] {
          statsLabel,
          behindLabel,
          daysGrid,
          readingTitle,
          readingText,
          markButton,
          timerButton,
          timerLabel,
          noteField
        }) {
      c.setVisible(false);
    }
    revalidate();
    repaint();
  }

  private void renderOverview() {
    emptyLabel.setVisible(false);
    programmeCombo.setVisible(true);
    editButton.setVisible(true);
    deleteButton.setVisible(true);
    for (JComponent c :
        new JComponent[] {
          statsLabel,
          daysGrid,
          readingTitle,
          readingText,
          markButton,
          timerButton,
          timerLabel,
          noteField
        }) {
      c.setVisible(true);
    }
    ProgrammeService.Overview o = overview;
    statsLabel.setText(
        Messages.format(
            "programme.stats",
            o.streak(),
            o.longestStreak(),
            o.totalMinutes(),
            o.doneDays().size(),
            o.totalDays()));
    behindLabel.setVisible(o.daysBehind() > 0 && !o.complete());
    behindLabel.setText(Messages.format("programme.behind", o.daysBehind()));
    daysGrid.removeAll();
    for (int day = 1; day <= o.totalDays(); day++) {
      daysGrid.add(dayButton(day, o));
    }
    renderSelectedDay();
    revalidate();
    repaint();
  }

  private JToggleButton dayButton(int day, ProgrammeService.Overview o) {
    boolean done = o.doneDays().contains(day);
    JToggleButton button = new JToggleButton(String.valueOf(day), day == selectedDay);
    button.setFocusable(true);
    if (done) {
      button.setIcon(new AppIcon(AppIcon.Name.CHECK, DesignTokens.accent(), 12));
      button.setIconTextGap(DesignTokens.SPACE_XS);
    }
    button
        .getAccessibleContext()
        .setAccessibleName(Messages.format(done ? "programme.day.done" : "programme.day", day));
    if (day == o.currentDay() && !o.complete()) button.setFont(DesignTokens.bodyStrongFont());
    button.addActionListener(event -> {
      selectedDay = day;
      renderOverview();
    });
    return button;
  }

  private void renderSelectedDay() {
    ProgrammeService.Overview o = overview;
    boolean done = o.doneDays().contains(selectedDay);
    readingTitle.setText(Messages.format("programme.reading.today", selectedDay));
    String reading = readingFor(o, selectedDay);
    readingText.setText(
        o.complete() && selectedDay == o.totalDays() && done
            ? reading + "\n" + Messages.get("programme.reading.done")
            : reading);
    markButton.setText(Messages.get(done ? "programme.mark.undone" : "programme.mark.done"));
    UiComponents.withIcon(markButton, AppIcon.Name.CHECK, markButton.getText());
  }

  private String readingFor(ProgrammeService.Overview o, int day) {
    return o.dailyPlan().get(day - 1);
  }

  private void toggleSelectedDay() {
    if (overview == null) return;
    long programmeId = overview.programme().id();
    int day = selectedDay;
    boolean done = !overview.doneDays().contains(day);
    runUpdate(
        () -> controller.programmeService().setDayDone(currentUserId(), programmeId, day, done),
        programmeId,
        "programme.error.update");
  }

  private void toggleTimer() {
    if (overview == null) return;
    if (!ticker.isRunning()) {
      elapsedSeconds = 0;
      timerLabel.setText(formatElapsed(0));
      timerButton.setText(Messages.get("programme.timer.stop"));
      ticker.start();
      return;
    }
    ticker.stop();
    int minutes = Math.max(1, (int) Math.round(elapsedSeconds / 60.0));
    timerButton.setText(Messages.get("programme.timer.start"));
    timerLabel.setText(Messages.get("programme.timer.idle"));
    long programmeId = overview.programme().id();
    int day = selectedDay;
    String note = noteField.getText();
    noteField.setText("");
    runUpdate(
        () ->
            controller
                .programmeService()
                .recordSession(currentUserId(), programmeId, day, minutes, note, LocalDate.now()),
        programmeId,
        "programme.error.time");
  }

  private void tick() {
    elapsedSeconds++;
    timerLabel.setText(formatElapsed(elapsedSeconds));
  }

  private static String formatElapsed(int seconds) {
    return String.format("%02d:%02d", seconds / 60, seconds % 60);
  }

  private void stopTimerQuietly() {
    ticker.stop();
    elapsedSeconds = 0;
    timerButton.setText(Messages.get("programme.timer.start"));
    timerLabel.setText(Messages.get("programme.timer.idle"));
  }

  private void deleteSelected() {
    if (overview == null) return;
    int choice =
        JOptionPane.showConfirmDialog(
            this,
            Messages.get("programme.delete.confirm"),
            Messages.get("programme.delete"),
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);
    if (choice != JOptionPane.YES_OPTION) return;
    long programmeId = overview.programme().id();
    stopTimerQuietly();
    runUpdate(
        () -> controller.programmeService().delete(currentUserId(), programmeId),
        null,
        "programme.error.update",
        Messages.get("programme.deleted"));
  }

  private void editSelected() {
    if (overview == null) return;
    ProgrammeService.Overview selected = overview;
    ProgrammeItem selectedItem = (ProgrammeItem) programmeCombo.getSelectedItem();
    JTextField title = new JTextField(selectedItem == null ? "" : selectedItem.title(), 28);
    JSpinner duration = new JSpinner(new SpinnerNumberModel(selected.totalDays(), 1, 366, 1));
    JTextArea plan = new JTextArea(String.join("\n", selected.dailyPlan()), 8, 40);
    plan.setLineWrap(true);
    plan.setWrapStyleWord(true);
    JPanel form = new JPanel(new GridBagLayout());
    GridBagConstraints constraints = new GridBagConstraints();
    constraints.insets = new Insets(5, 5, 5, 8);
    constraints.anchor = GridBagConstraints.WEST;
    constraints.fill = GridBagConstraints.HORIZONTAL;
    constraints.gridx = 0;
    constraints.gridy = 0;
    form.add(new JLabel(Messages.get("programme.create.name")), constraints);
    constraints.gridx = 1;
    constraints.weightx = 1;
    form.add(title, constraints);
    constraints.gridx = 0;
    constraints.gridy++;
    constraints.weightx = 0;
    form.add(new JLabel(Messages.get("programme.create.duration")), constraints);
    constraints.gridx = 1;
    constraints.weightx = 1;
    form.add(duration, constraints);
    constraints.gridx = 0;
    constraints.gridy++;
    constraints.gridwidth = 2;
    constraints.weightx = 1;
    form.add(new JLabel(Messages.get("programme.create.plan")), constraints);
    constraints.gridy++;
    constraints.weighty = 1;
    constraints.fill = GridBagConstraints.BOTH;
    JScrollPane planScroll = new JScrollPane(plan);
    planScroll.setPreferredSize(new Dimension(480, 190));
    form.add(planScroll, constraints);
    InlineMessage editMessage = new InlineMessage();
    constraints.gridy++;
    constraints.weighty = 0;
    constraints.fill = GridBagConstraints.HORIZONTAL;
    form.add(editMessage, constraints);
    editMessage.dismissOn(title, duration, plan);
    DialogFocus.focusWhenShown(
        form, () -> editMessage.firstFlagged() != null ? editMessage.firstFlagged() : title);
    int newDuration;
    List<String> dailyPlan;
    while (true) {
      int choice =
          JOptionPane.showConfirmDialog(
              this,
              form,
              Messages.get("programme.edit"),
              JOptionPane.OK_CANCEL_OPTION,
              JOptionPane.PLAIN_MESSAGE);
      if (choice != JOptionPane.OK_OPTION) return;
      newDuration = (Integer) duration.getValue();
      dailyPlan = planLines(plan.getText());
      if (title.getText().isBlank()) {
        editMessage.error(Messages.get("programme.create.title.required"), title);
      } else if (dailyPlan.size() != newDuration) {
        editMessage.error(
            Messages.format("programme.create.plan.count", dailyPlan.size(), newDuration), plan);
      } else {
        break;
      }
    }
    if (newDuration < selected.totalDays()
        && JOptionPane.showConfirmDialog(
                this,
                Messages.get("programme.edit.shrink.confirm"),
                Messages.get("programme.edit"),
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE)
            != JOptionPane.YES_OPTION) return;
    long programmeId = selected.programme().id();
    int days = newDuration;
    List<String> steps = dailyPlan;
    runUpdate(
        () ->
            controller
                .programmeService()
                .updateCustom(currentUserId(), programmeId, title.getText(), days, steps),
        programmeId,
        "programme.error.update");
  }

  /** Runs a write off the EDT, then reloads. {@code reloadId} null reloads the default pick. */
  private void runUpdate(Runnable action, Long reloadId, String errorKey) {
    runUpdate(action, reloadId, errorKey, null);
  }

  private void runUpdate(Runnable action, Long reloadId, String errorKey, String successText) {
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        action.run();
        return null;
      }

      @Override
      protected void done() {
        setCursor(Cursor.getDefaultCursor());
        try {
          get();
          statusMessage.clearError();
          if (successText != null) statusMessage.success(successText);
          load(reloadId);
        } catch (Exception exception) {
          showError(Messages.get(errorKey), exception);
        }
      }
    }.execute();
  }

  private long currentUserId() {
    return utilisateurService
        .findActive()
        .orElseThrow(() -> new IllegalStateException(Messages.get("common.profile.missing")))
        .id();
  }

  private void showError(String title, Throwable exception) {
    statusMessage.error(details(title, exception));
  }

  private static String details(String title, Throwable exception) {
    Throwable cause = exception;
    while (cause.getCause() != null && cause.getCause() != cause) cause = cause.getCause();
    return Messages.format("common.error.details", title, cause.getMessage());
  }

  private record ProgrammeItem(Programme programme, String title) {
    @Override
    public String toString() {
      return Messages.format("programme.item", title, programme.dateDebut());
    }
  }
}
