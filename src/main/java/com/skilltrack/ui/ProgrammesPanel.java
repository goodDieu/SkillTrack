package com.skilltrack.ui;

import com.skilltrack.controller.AppController;
import com.skilltrack.model.Programme;
import com.skilltrack.model.ProgrammeType;
import com.skilltrack.service.ProgrammeService;
import com.skilltrack.service.UtilisateurService;
import java.awt.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import javax.swing.*;

/**
 * Guided programmes screen (delivery 3a: reading plans). Tracks references and time only; no
 * scripture text is embedded. All database access runs off the EDT in {@link SwingWorker}s.
 */
public final class ProgrammesPanel extends JPanel {
  private static final String[] READING_PACKS = {
    "bible-essentiel-30", "bible-integral-30", "coran-30"
  };

  private record Loaded(List<Programme> programmes, ProgrammeService.Overview overview) {}

  private final AppController controller;
  private final UtilisateurService utilisateurService;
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
  private final JButton deleteButton = new JButton(Messages.get("programme.delete"));
  private final JLabel emptyLabel = new JLabel(Messages.get("programme.none"));
  private final Timer ticker = new Timer(1000, event -> tick());
  private ProgrammeService.Overview overview;
  private int selectedDay = 1;
  private int elapsedSeconds;
  private boolean updatingCombo;
  private SwingWorker<Loaded, Void> activeLoad;

  public ProgrammesPanel(AppController controller, UtilisateurService utilisateurService) {
    this.controller = Objects.requireNonNull(controller);
    this.utilisateurService = Objects.requireNonNull(utilisateurService);
    setLayout(new BorderLayout(0, 16));
    setOpaque(false);

    JLabel title = new JLabel(Messages.get("programme.title"));
    title.setFont(title.getFont().deriveFont(Font.BOLD, 26f));
    JTextArea subtitle = new JTextArea(Messages.get("programme.subtitle"));
    styleWrapped(subtitle);
    subtitle.setForeground(UIManager.getColor("Label.disabledForeground"));
    JPanel header = new JPanel();
    header.setOpaque(false);
    header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
    header.add(title);
    header.add(Box.createVerticalStrut(4));
    header.add(subtitle);
    add(header, BorderLayout.NORTH);

    JPanel body = new JPanel();
    body.setOpaque(false);
    body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
    body.add(buildGallery());
    body.add(Box.createVerticalStrut(18));
    body.add(buildDetail());
    JScrollPane scroll = new JScrollPane(body);
    scroll.setBorder(BorderFactory.createEmptyBorder());
    scroll.setOpaque(false);
    scroll.getViewport().setOpaque(false);
    scroll.getVerticalScrollBar().setUnitIncrement(16);
    add(scroll, BorderLayout.CENTER);
    renderEmpty();
  }

  private JPanel buildGallery() {
    JPanel section = new JPanel(new BorderLayout(0, 8));
    section.setOpaque(false);
    section.setAlignmentX(Component.LEFT_ALIGNMENT);
    JLabel label = new JLabel(Messages.get("programme.gallery"));
    label.setFont(label.getFont().deriveFont(Font.BOLD, 16f));
    section.add(label, BorderLayout.NORTH);
    JPanel cards = new JPanel(new GridLayout(1, READING_PACKS.length, 12, 0));
    cards.setOpaque(false);
    for (String packId : READING_PACKS) cards.add(packCard(packId));
    section.add(cards, BorderLayout.CENTER);
    section.setMaximumSize(new Dimension(Integer.MAX_VALUE, section.getPreferredSize().height));
    return section;
  }

  private JPanel packCard(String packId) {
    JPanel card = new JPanel(new BorderLayout(0, 8));
    card.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor"), 1, true),
            BorderFactory.createEmptyBorder(12, 12, 12, 12)));
    String titleText = Messages.get("programme.pack." + packId + ".title");
    JLabel name = new JLabel(titleText);
    name.setFont(name.getFont().deriveFont(Font.BOLD, 14f));
    JTextArea description = new JTextArea(Messages.get("programme.pack." + packId + ".desc"));
    styleWrapped(description);
    JButton start = new JButton(Messages.get("programme.start"));
    UiComponents.withIcon(start, AppIcon.Name.PLUS, Messages.get("programme.start"));
    start.putClientProperty("JButton.buttonType", "roundRect");
    start.getAccessibleContext().setAccessibleName(titleText);
    start.addActionListener(event -> startProgramme(packId, titleText));
    card.add(name, BorderLayout.NORTH);
    card.add(description, BorderLayout.CENTER);
    JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    actions.setOpaque(false);
    actions.add(start);
    card.add(actions, BorderLayout.SOUTH);
    return card;
  }

  private JPanel buildDetail() {
    JPanel section = new JPanel();
    section.setOpaque(false);
    section.setLayout(new BoxLayout(section, BoxLayout.Y_AXIS));
    section.setAlignmentX(Component.LEFT_ALIGNMENT);

    JLabel mine = new JLabel(Messages.get("programme.mine"));
    mine.setFont(mine.getFont().deriveFont(Font.BOLD, 16f));
    JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
    top.setOpaque(false);
    programmeCombo.getAccessibleContext().setAccessibleName(Messages.get("programme.mine"));
    programmeCombo.addActionListener(
        event -> {
          if (updatingCombo) return;
          ProgrammeItem item = (ProgrammeItem) programmeCombo.getSelectedItem();
          if (item != null) load(item.programme().id());
        });
    UiComponents.withIcon(deleteButton, AppIcon.Name.DELETE, Messages.get("programme.delete"));
    deleteButton.addActionListener(event -> deleteSelected());
    top.add(mine);
    top.add(programmeCombo);
    top.add(deleteButton);

    emptyLabel.setForeground(UIManager.getColor("Label.disabledForeground"));
    statsLabel.setFont(statsLabel.getFont().deriveFont(Font.BOLD));
    readingTitle.setFont(readingTitle.getFont().deriveFont(Font.BOLD, 18f));
    styleWrapped(readingText);
    readingText.setFont(readingText.getFont().deriveFont(15f));
    daysGrid.setOpaque(false);

    markButton.putClientProperty("JButton.buttonType", "roundRect");
    markButton.addActionListener(event -> toggleSelectedDay());
    timerButton.addActionListener(event -> toggleTimer());
    timerLabel.setFont(timerLabel.getFont().deriveFont(Font.BOLD, 20f));
    noteField.putClientProperty("JTextField.placeholderText", Messages.get("programme.note"));
    noteField.getAccessibleContext().setAccessibleName(Messages.get("programme.note"));
    JPanel timerRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
    timerRow.setOpaque(false);
    timerRow.add(timerLabel);
    timerRow.add(timerButton);
    timerRow.add(noteField);
    timerRow.add(markButton);

    for (JComponent c :
        new JComponent[] {
          mine, top, emptyLabel, statsLabel, behindLabel, daysGrid, readingTitle, readingText,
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
            if (programmes.isEmpty()) return new Loaded(programmes, null);
            Programme chosen =
                programmes.stream()
                    .filter(p -> preferredId != null && p.id() == preferredId)
                    .findFirst()
                    .orElse(programmes.get(0));
            return new Loaded(
                programmes,
                controller.programmeService().overview(userId, chosen.id(), LocalDate.now()));
          }

          @Override
          protected void done() {
            if (isCancelled() || activeLoad != this) return;
            try {
              apply(get());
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
      for (Programme programme : loaded.programmes())
        programmeCombo.addItem(new ProgrammeItem(programme));
      if (loaded.overview() != null) {
        for (int i = 0; i < programmeCombo.getItemCount(); i++) {
          if (programmeCombo.getItemAt(i).programme().id()
              == loaded.overview().programme().id()) {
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
    deleteButton.setVisible(false);
    for (JComponent c :
        new JComponent[] {statsLabel, behindLabel, daysGrid, readingTitle, readingText, markButton,
          timerButton, timerLabel, noteField}) {
      c.setVisible(false);
    }
    revalidate();
    repaint();
  }

  private void renderOverview() {
    emptyLabel.setVisible(false);
    programmeCombo.setVisible(true);
    deleteButton.setVisible(true);
    for (JComponent c :
        new JComponent[] {statsLabel, daysGrid, readingTitle, readingText, markButton, timerButton,
          timerLabel, noteField}) {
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
    JToggleButton button = new JToggleButton((done ? "\u2713 " : "") + day, day == selectedDay);
    button.setFocusable(true);
    button.putClientProperty("JButton.buttonType", "roundRect");
    button.getAccessibleContext()
        .setAccessibleName(Messages.format("programme.day", day) + (done ? " \u2713" : ""));
    if (day == o.currentDay() && !o.complete()) button.setFont(button.getFont().deriveFont(Font.BOLD));
    button.addActionListener(
        event -> {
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
    readingText.setText(o.complete() && selectedDay == o.totalDays() && done
        ? reading + "\n" + Messages.get("programme.reading.done")
        : reading);
    markButton.setText(Messages.get(done ? "programme.mark.undone" : "programme.mark.done"));
    UiComponents.withIcon(markButton, AppIcon.Name.CHECK, markButton.getText());
  }

  private String readingFor(ProgrammeService.Overview o, int day) {
    return com.skilltrack.service.ReadingPlan.load(o.programme().packId()).readingForDay(day);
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
                .recordSession(
                    currentUserId(), programmeId, day, minutes, note, LocalDate.now()),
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

  private void startProgramme(String packId, String title) {
    runUpdate(
        () -> controller.programmeService()
            .start(currentUserId(), ProgrammeType.LECTURE, packId, title, LocalDate.now()),
        null,
        "programme.error.start");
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
        "programme.error.update");
  }

  /** Runs a write off the EDT, then reloads. {@code reloadId} null reloads the default pick. */
  private void runUpdate(Runnable action, Long reloadId, String errorKey) {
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
    Throwable cause = exception;
    while (cause.getCause() != null && cause.getCause() != cause) cause = cause.getCause();
    JOptionPane.showMessageDialog(
        this,
        Messages.format("common.error.details", title, cause.getMessage()),
        Messages.get("common.error"),
        JOptionPane.ERROR_MESSAGE);
  }

  private record ProgrammeItem(Programme programme) {
    @Override
    public String toString() {
      return Messages.get("programme.pack." + programme.packId() + ".title")
          + " \u00B7 " + programme.dateDebut();
    }
  }
}
