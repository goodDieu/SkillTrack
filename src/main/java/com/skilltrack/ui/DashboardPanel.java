package com.skilltrack.ui;

import com.skilltrack.controller.AppController;
import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import com.skilltrack.model.Demarche;
import com.skilltrack.model.Jalon;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.model.TemplateAsset;
import com.skilltrack.model.TemplateImageSlot;
import com.skilltrack.model.TemplateStyle;
import com.skilltrack.model.Utilisateur;
import com.skilltrack.service.ProgressionCalculator;
import com.skilltrack.service.UtilisateurService;
import com.skilltrack.service.WeeklyJournalAggregator;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.WeekFields;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.swing.*;

/**
 * Home dashboard featuring circular Donut analytics (Challenges & Objectives), Top 3 Focus banner,
 * Priority Objectives progress bars, and an interactive Weekly Activity Journal.
 */
public final class DashboardPanel extends JPanel {
  private static final Color COLOR_TODO = new Color(100, 116, 139);
  private static final Color COLOR_IN_PROGRESS = new Color(245, 158, 11);
  private static final Color COLOR_DONE = new Color(16, 185, 129);
  private static final Color COLOR_PLANNED = new Color(99, 102, 241);

  private final AppController controller;
  private final UtilisateurService utilisateurService;
  private final JLabel avatarLabel = new JLabel();
  private final JLabel greetingTitle;
  private final JLabel subtitle;
  private final JPanel focusBanner = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
  private final JPanel metricCards = new JPanel(new GridLayout(1, 4, 12, 12));
  private final JPanel challengeDonutCard = new JPanel(new BorderLayout(0, 12));
  private final DonutChartPanel challengeDonut = new DonutChartPanel();
  private final JPanel objectiveDonutCard = new JPanel(new BorderLayout(0, 12));
  private final DonutChartPanel objectiveDonut = new DonutChartPanel();
  private final JPanel topObjectivesPanel = new JPanel();
  private final JPanel journalCard = new JPanel(new BorderLayout(0, 14));
  private final JLabel weekTitleLabel = new JLabel();
  private final JLabel weekSummaryLabel = new JLabel();
  private final JPanel weekStripPanel = new JPanel(new GridLayout(1, 7, 8, 8));
  private final JLabel selectedDayHeading = new JLabel();
  private final JPanel selectedDayTimeline = new JPanel();

  private BufferedImage avatarImage;
  private String currentProfileName = Messages.get("dashboard.progress");
  private LocalDate currentWeekMonday = WeeklyJournalAggregator.mondayOf(LocalDate.now());
  private LocalDate selectedDay = LocalDate.now();
  private DashboardSnapshot lastSnapshot =
      new DashboardSnapshot(
          Messages.get("dashboard.progress"),
          List.of(),
          Set.of(),
          List.of(),
          Map.of(),
          WeeklyJournalAggregator.aggregate(
              WeeklyJournalAggregator.mondayOf(LocalDate.now()),
              List.of(),
              List.of(),
              List.of(),
              Map.of()),
          null);
  private SwingWorker<DashboardSnapshot, Void> activeRefresh;

  public DashboardPanel(AppController controller, UtilisateurService utilisateurService) {
    this.controller = controller;
    this.utilisateurService = utilisateurService;
    setOpaque(false);
    setLayout(new BorderLayout(0, 16));

    // Header: avatar + greeting + Top 3 Focus chips
    JPanel header = new JPanel(new BorderLayout(14, 0));
    header.setOpaque(false);
    avatarLabel.setPreferredSize(new Dimension(54, 54));
    avatarLabel.setHorizontalAlignment(SwingConstants.CENTER);
    updateAvatarIcon();

    JPanel greeting = new JPanel();
    greeting.setOpaque(false);
    greeting.setLayout(new BoxLayout(greeting, BoxLayout.Y_AXIS));
    greetingTitle =
        new JLabel(Messages.format("dashboard.greeting", Messages.get("dashboard.progress")));
    greetingTitle.setFont(greetingTitle.getFont().deriveFont(Font.BOLD, 26f));
    subtitle = new JLabel(formatTodaySubtitle());
    subtitle.getAccessibleContext().setAccessibleName(subtitle.getText());
    subtitle.setForeground(AppThemePalette.currentPalette().muted());
    greeting.add(greetingTitle);
    greeting.add(Box.createVerticalStrut(4));
    greeting.add(subtitle);

    JPanel headerIdentity = new JPanel(new BorderLayout(14, 0));
    headerIdentity.setOpaque(false);
    headerIdentity.add(avatarLabel, BorderLayout.WEST);
    headerIdentity.add(greeting, BorderLayout.CENTER);
    focusBanner.setOpaque(false);
    header.add(headerIdentity, BorderLayout.WEST);
    header.add(focusBanner, BorderLayout.EAST);
    add(header, BorderLayout.NORTH);

    // Scrollable main body
    JPanel body = new DashboardContentPanel();
    body.setOpaque(false);
    body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

    metricCards.setOpaque(false);
    metricCards.setAlignmentX(LEFT_ALIGNMENT);
    metricCards.getAccessibleContext().setAccessibleName(Messages.get("dashboard.metrics"));

    JPanel donutsRow = new JPanel(new GridLayout(1, 2, 16, 16));
    donutsRow.setOpaque(false);
    donutsRow.setAlignmentX(LEFT_ALIGNMENT);
    buildChallengeDonutCard();
    buildObjectiveDonutCard();
    donutsRow.add(challengeDonutCard);
    donutsRow.add(objectiveDonutCard);

    buildJournalCard();
    journalCard.setAlignmentX(LEFT_ALIGNMENT);

    body.add(metricCards);
    body.add(Box.createVerticalStrut(16));
    body.add(donutsRow);
    body.add(Box.createVerticalStrut(16));
    body.add(journalCard);
    body.add(Box.createVerticalStrut(8));

    JScrollPane scroll = new JScrollPane(body);
    scroll.setBorder(BorderFactory.createEmptyBorder());
    scroll.setOpaque(false);
    scroll.getViewport().setOpaque(false);
    scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    scroll.getVerticalScrollBar().setUnitIncrement(18);
    add(scroll, BorderLayout.CENTER);

    renderSnapshot(lastSnapshot);
    refreshData();
  }

  private void buildChallengeDonutCard() {
    challengeDonutCard.setBackground(AppThemePalette.currentPalette().surface());
    challengeDonutCard.setBorder(AppThemePalette.cardBorder(AppThemePalette.currentStyle()));
    JLabel heading = new JLabel(Messages.get("dashboard.donut.challenges"));
    heading.setFont(heading.getFont().deriveFont(Font.BOLD, 15f));
    challengeDonutCard.add(heading, BorderLayout.NORTH);
    challengeDonutCard.add(challengeDonut, BorderLayout.CENTER);
  }

  private void buildObjectiveDonutCard() {
    objectiveDonutCard.setBackground(AppThemePalette.currentPalette().surface());
    objectiveDonutCard.setBorder(AppThemePalette.cardBorder(AppThemePalette.currentStyle()));
    JLabel heading = new JLabel(Messages.get("dashboard.donut.objectives"));
    heading.setFont(heading.getFont().deriveFont(Font.BOLD, 15f));
    objectiveDonutCard.add(heading, BorderLayout.NORTH);

    JPanel center = new JPanel(new BorderLayout(0, 12));
    center.setOpaque(false);
    center.add(objectiveDonut, BorderLayout.NORTH);

    topObjectivesPanel.setOpaque(false);
    topObjectivesPanel.setLayout(new BoxLayout(topObjectivesPanel, BoxLayout.Y_AXIS));
    center.add(topObjectivesPanel, BorderLayout.CENTER);
    objectiveDonutCard.add(center, BorderLayout.CENTER);
  }

  private void buildJournalCard() {
    journalCard.setBackground(AppThemePalette.currentPalette().surface());
    journalCard.setBorder(AppThemePalette.cardBorder(AppThemePalette.currentStyle()));

    JPanel topBar = new JPanel(new BorderLayout(12, 8));
    topBar.setOpaque(false);

    JPanel titleAndSummary = new JPanel();
    titleAndSummary.setOpaque(false);
    titleAndSummary.setLayout(new BoxLayout(titleAndSummary, BoxLayout.Y_AXIS));
    JLabel title = new JLabel(Messages.get("dashboard.journal.title"));
    title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
    weekSummaryLabel.setForeground(AppThemePalette.currentPalette().muted());
    titleAndSummary.add(title);
    titleAndSummary.add(Box.createVerticalStrut(2));
    titleAndSummary.add(weekSummaryLabel);

    JPanel nav = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
    nav.setOpaque(false);
    JButton prevWeek = new JButton("◀");
    prevWeek.putClientProperty("JButton.buttonType", "roundRect");
    prevWeek.addActionListener(event -> shiftWeek(-1));
    weekTitleLabel.setFont(weekTitleLabel.getFont().deriveFont(Font.BOLD, 12.5f));
    weekTitleLabel.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
    JButton nextWeek = new JButton("▶");
    nextWeek.putClientProperty("JButton.buttonType", "roundRect");
    nextWeek.addActionListener(event -> shiftWeek(1));
    JButton thisWeek = new JButton(Messages.get("dashboard.journal.today"));
    thisWeek.addActionListener(
        event -> {
          LocalDate today = LocalDate.now();
          currentWeekMonday = WeeklyJournalAggregator.mondayOf(today);
          selectedDay = today;
          refreshData();
        });
    nav.add(prevWeek);
    nav.add(weekTitleLabel);
    nav.add(nextWeek);
    nav.add(thisWeek);

    topBar.add(titleAndSummary, BorderLayout.WEST);
    topBar.add(nav, BorderLayout.EAST);

    weekStripPanel.setOpaque(false);

    JPanel timelineBox = new JPanel(new BorderLayout(0, 8));
    timelineBox.setOpaque(false);
    selectedDayHeading.setFont(selectedDayHeading.getFont().deriveFont(Font.BOLD, 13f));
    selectedDayTimeline.setOpaque(false);
    selectedDayTimeline.setLayout(new BoxLayout(selectedDayTimeline, BoxLayout.Y_AXIS));
    timelineBox.add(selectedDayHeading, BorderLayout.NORTH);
    timelineBox.add(selectedDayTimeline, BorderLayout.CENTER);

    JPanel body = new JPanel(new BorderLayout(0, 14));
    body.setOpaque(false);
    body.add(weekStripPanel, BorderLayout.NORTH);
    body.add(timelineBox, BorderLayout.CENTER);

    journalCard.add(topBar, BorderLayout.NORTH);
    journalCard.add(body, BorderLayout.CENTER);
  }

  private void shiftWeek(int deltaWeeks) {
    currentWeekMonday = currentWeekMonday.plusWeeks(deltaWeeks);
    LocalDate today = LocalDate.now();
    if (!today.isBefore(currentWeekMonday) && !today.isAfter(currentWeekMonday.plusDays(6))) {
      selectedDay = today;
    } else {
      selectedDay = currentWeekMonday;
    }
    refreshData();
  }

  void setAvatarImage(BufferedImage avatar) {
    this.avatarImage = avatar;
    updateAvatarIcon();
  }

  void refreshData() {
    if (activeRefresh != null && !activeRefresh.isDone()) {
      activeRefresh.cancel(true);
    }
    LocalDate weekStart = currentWeekMonday;
    LocalDate weekEnd = weekStart.plusDays(6);
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    SwingWorker<DashboardSnapshot, Void> worker =
        new SwingWorker<>() {
          @Override
          protected DashboardSnapshot doInBackground() {
            Utilisateur activeUser =
                utilisateurService
                    .findActive()
                    .orElseThrow(
                        () -> new IllegalStateException(Messages.get("common.profile.missing")));
            String profileName =
                activeUser.nom() == null || activeUser.nom().isBlank()
                    ? Messages.get("dashboard.progress")
                    : activeUser.nom();
            long userId = activeUser.id();
            List<Defi> challenges = controller.defiService().findAll(userId);
            Set<Long> focusedIds = controller.defiService().findFocusedIds(userId);
            List<Objectif> objectives = controller.objectifService().findAll(userId);
            Map<Long, List<Jalon>> milestonesByObjective =
                controller.objectifService().findMilestonesForUser(userId);
            List<Demarche> weekSteps =
                controller.demarcheService().findByUserInRange(userId, weekStart, weekEnd);
            WeeklyJournalAggregator.WeeklySummary weeklySummary =
                WeeklyJournalAggregator.aggregate(
                    weekStart, challenges, weekSteps, objectives, milestonesByObjective);
            Map<TemplateImageSlot, TemplateAsset> assets =
                controller.templateStudioService().loadAssets(userId);
            TemplateAsset avatarAsset = assets.get(TemplateImageSlot.PROFILE_AVATAR);
            BufferedImage avatar =
                avatarAsset == null
                    ? null
                    : AvatarHelper.decodeSquareAvatar(avatarAsset.imageData());
            return new DashboardSnapshot(
                profileName,
                challenges,
                focusedIds,
                objectives,
                milestonesByObjective,
                weeklySummary,
                avatar);
          }

          @Override
          protected void done() {
            if (isCancelled() || activeRefresh != this) return;
            setCursor(Cursor.getDefaultCursor());
            try {
              renderSnapshot(get());
            } catch (Exception exception) {
              Throwable cause = rootCause(exception);
              JOptionPane.showMessageDialog(
                  DashboardPanel.this,
                  Messages.format(
                      "common.error.details",
                      Messages.get("challenge.error.load"),
                      cause.getMessage()),
                  Messages.get("common.error"),
                  JOptionPane.ERROR_MESSAGE);
            }
          }
        };
    activeRefresh = worker;
    worker.execute();
  }

  void refreshProfileName() {
    SwingWorker<String, Void> worker =
        new SwingWorker<>() {
          @Override
          protected String doInBackground() {
            return utilisateurService
                .findActive()
                .map(Utilisateur::nom)
                .filter(name -> !name.isBlank())
                .orElse(Messages.get("dashboard.progress"));
          }

          @Override
          protected void done() {
            try {
              currentProfileName = get();
              greetingTitle.setText(Messages.format("dashboard.greeting", currentProfileName));
              updateAvatarIcon();
            } catch (Exception ignored) {
              currentProfileName = Messages.get("dashboard.progress");
              greetingTitle.setText(Messages.format("dashboard.greeting", currentProfileName));
              updateAvatarIcon();
            }
          }
        };
    worker.execute();
  }

  void refreshThemeColors() {
    TemplateStyle style = AppThemePalette.currentStyle();
    AppThemePalette.Palette palette = AppThemePalette.forStyle(style);
    subtitle.setForeground(palette.muted());
    weekSummaryLabel.setForeground(palette.muted());
    challengeDonutCard.setBackground(palette.surface());
    challengeDonutCard.setBorder(AppThemePalette.cardBorder(style));
    objectiveDonutCard.setBackground(palette.surface());
    objectiveDonutCard.setBorder(AppThemePalette.cardBorder(style));
    journalCard.setBackground(palette.surface());
    journalCard.setBorder(AppThemePalette.cardBorder(style));
    challengeDonut.refreshThemeColors();
    objectiveDonut.refreshThemeColors();
    updateAvatarIcon();
    renderSnapshot(lastSnapshot);
  }

  private void renderSnapshot(DashboardSnapshot snapshot) {
    this.lastSnapshot = snapshot;
    currentProfileName = snapshot.profileName();
    if (snapshot.avatarImage() != null || avatarImage == null) {
      avatarImage = snapshot.avatarImage();
    }
    updateAvatarIcon();
    greetingTitle.setText(Messages.format("dashboard.greeting", snapshot.profileName()));
    String dateText = formatTodaySubtitle();
    subtitle.setText(dateText);
    subtitle.getAccessibleContext().setAccessibleName(dateText);

    renderFocusBanner(snapshot);
    renderMetrics(snapshot.challenges());
    renderChallengeDonut(snapshot.challenges());
    renderObjectiveDonutAndBars(snapshot.objectives(), snapshot.milestonesByObjective());
    renderWeeklyJournal(snapshot.weeklySummary());

    revalidate();
    repaint();
  }

  private void renderFocusBanner(DashboardSnapshot snapshot) {
    focusBanner.removeAll();
    List<Defi> focused =
        snapshot.challenges().stream()
            .filter(
                d ->
                    snapshot.focusedIds().contains(d.id())
                        && (d.statut() == DefiStatut.OUVERT || d.statut() == DefiStatut.EN_COURS))
            .limit(3)
            .toList();
    if (focused.isEmpty()) return;

    AppThemePalette.Palette palette = AppThemePalette.currentPalette();
    JLabel prefix = new JLabel(Messages.get("dashboard.focus.title") + ":");
    prefix.setFont(prefix.getFont().deriveFont(Font.BOLD, 11.5f));
    prefix.setForeground(palette.muted());
    focusBanner.add(prefix);

    for (Defi defi : focused) {
      String label =
          defi.titre().length() > 22 ? defi.titre().substring(0, 20) + "…" : defi.titre();
      JLabel pill = new JLabel("★ " + label);
      pill.setOpaque(true);
      pill.setBackground(
          new Color(
              palette.accent().getRed(),
              palette.accent().getGreen(),
              palette.accent().getBlue(),
              palette.dark() ? 55 : 28));
      pill.setForeground(palette.accent());
      pill.setFont(pill.getFont().deriveFont(Font.BOLD, 11.5f));
      pill.setBorder(BorderFactory.createEmptyBorder(4, 9, 4, 9));
      pill.setToolTipText(defi.titre());
      focusBanner.add(pill);
    }
  }

  private void renderMetrics(List<Defi> challenges) {
    long active =
        challenges.stream()
            .filter(
                defi ->
                    defi.statut() == DefiStatut.OUVERT || defi.statut() == DefiStatut.EN_COURS)
            .count();
    long resolved =
        challenges.stream().filter(defi -> defi.statut() == DefiStatut.RÉSOLU).count();
    int resolution =
        challenges.isEmpty() ? 0 : (int) Math.round(resolved * 100.0 / challenges.size());
    LocalDate today = LocalDate.now();
    LocalDate windowStart = today.minusDays(6);
    long resolvedLastSevenDays =
        challenges.stream()
            .filter(
                defi ->
                    defi.dateResolution()
                        .map(java.time.LocalDateTime::toLocalDate)
                        .filter(date -> !date.isBefore(windowStart) && !date.isAfter(today))
                        .isPresent())
            .count();

    metricCards.removeAll();
    metricCards.add(
        metric(
            Messages.get("dashboard.active"),
            String.valueOf(active),
            Messages.get("dashboard.active.caption")));
    metricCards.add(
        metric(
            Messages.get("dashboard.resolved"),
            String.valueOf(resolved),
            Messages.get("dashboard.resolved.caption")));
    metricCards.add(
        metric(
            Messages.get("dashboard.week"),
            String.valueOf(resolvedLastSevenDays),
            Messages.get("dashboard.week.caption")));
    metricCards.add(
        metric(
            Messages.get("dashboard.rate"),
            resolution + " %",
            Messages.get("dashboard.rate.caption")));
  }

  private void renderChallengeDonut(List<Defi> challenges) {
    long todo = challenges.stream().filter(d -> d.statut() == DefiStatut.OUVERT).count();
    long doing = challenges.stream().filter(d -> d.statut() == DefiStatut.EN_COURS).count();
    long done = challenges.stream().filter(d -> d.statut() == DefiStatut.RÉSOLU).count();
    long total = todo + doing + done;
    int pct = total == 0 ? 0 : (int) Math.round(done * 100.0 / total);

    AppThemePalette.Palette palette = AppThemePalette.currentPalette();
    challengeDonut.setData(
        List.of(
            new DonutChartPanel.Slice(Messages.get("kanban.column.todo"), todo, COLOR_TODO),
            new DonutChartPanel.Slice(
                Messages.get("kanban.column.doing"), doing, palette.accent()),
            new DonutChartPanel.Slice(Messages.get("kanban.column.done"), done, COLOR_DONE)),
        pct + " %",
        Messages.get("dashboard.donut.challenges.caption"));
  }

  private void renderObjectiveDonutAndBars(
      List<Objectif> objectives, Map<Long, List<Jalon>> milestonesByObjective) {
    List<Objectif> activeOrDone =
        objectives.stream().filter(o -> o.statut() != ObjectifStatut.ABANDONNÉ).toList();
    long planned =
        activeOrDone.stream().filter(o -> o.statut() == ObjectifStatut.PLANIFIÉ).count();
    long inProgress =
        activeOrDone.stream().filter(o -> o.statut() == ObjectifStatut.EN_COURS).count();
    long achieved =
        activeOrDone.stream().filter(o -> o.statut() == ObjectifStatut.ATTEINT).count();

    double avgProgress = 0.0;
    if (!activeOrDone.isEmpty()) {
      double sum = 0.0;
      for (Objectif objectif : activeOrDone) {
        sum += computeObjectiveProgress(objectif, milestonesByObjective);
      }
      avgProgress = sum / activeOrDone.size();
    }

    objectiveDonut.setData(
        List.of(
            new DonutChartPanel.Slice(
                Messages.get("objective.status.planned"), planned, COLOR_PLANNED),
            new DonutChartPanel.Slice(
                Messages.get("objective.status.inprogress"), inProgress, COLOR_IN_PROGRESS),
            new DonutChartPanel.Slice(
                Messages.get("objective.status.achieved"), achieved, COLOR_DONE)),
        Math.round(avgProgress) + " %",
        Messages.get("dashboard.donut.objectives.caption"));

    AppThemePalette.Palette palette = AppThemePalette.currentPalette();
    topObjectivesPanel.removeAll();
    JLabel sub = new JLabel(Messages.get("dashboard.objectives.top"));
    sub.setFont(sub.getFont().deriveFont(Font.BOLD, 12f));
    sub.setForeground(palette.muted());
    sub.setAlignmentX(LEFT_ALIGNMENT);
    topObjectivesPanel.add(sub);
    topObjectivesPanel.add(Box.createVerticalStrut(6));

    List<Objectif> topThree =
        activeOrDone.stream()
            .sorted(
                Comparator.comparing((Objectif o) -> o.statut() == ObjectifStatut.ATTEINT)
                    .thenComparing(Comparator.comparingInt(Objectif::priorite).reversed())
                    .thenComparing(Objectif::dateCible))
            .limit(3)
            .toList();

    if (topThree.isEmpty()) {
      JLabel empty = new JLabel(Messages.get("dashboard.objectives.empty"));
      empty.setForeground(palette.muted());
      empty.setAlignmentX(LEFT_ALIGNMENT);
      topObjectivesPanel.add(empty);
      return;
    }

    LocalDate today = LocalDate.now();
    for (Objectif objectif : topThree) {
      int progress = (int) Math.round(computeObjectiveProgress(objectif, milestonesByObjective));
      JPanel row = new JPanel(new BorderLayout(8, 3));
      row.setOpaque(false);
      row.setAlignmentX(LEFT_ALIGNMENT);
      row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));

      JLabel name = new JLabel(objectif.titre());
      name.setFont(name.getFont().deriveFont(Font.BOLD, 12f));
      String badgeText;
      if (objectif.statut() == ObjectifStatut.ATTEINT) {
        badgeText = Messages.get("dashboard.objectives.done");
      } else {
        long days = ChronoUnit.DAYS.between(today, objectif.dateCible().toLocalDate());
        badgeText =
            days < 0
                ? Messages.get("dashboard.objectives.overdue")
                : Messages.format("dashboard.objectives.days.left", days);
      }
      JLabel meta = new JLabel(progress + " % · " + badgeText);
      meta.setForeground(palette.muted());
      meta.setFont(meta.getFont().deriveFont(Font.PLAIN, 11f));

      JProgressBar bar = new JProgressBar(0, 100);
      bar.setValue(progress);
      bar.setPreferredSize(new Dimension(100, 7));
      bar.setForeground(
          objectif.statut() == ObjectifStatut.ATTEINT ? COLOR_DONE : palette.accent());

      JPanel labels = new JPanel(new BorderLayout(8, 0));
      labels.setOpaque(false);
      labels.add(name, BorderLayout.CENTER);
      labels.add(meta, BorderLayout.EAST);

      row.add(labels, BorderLayout.NORTH);
      row.add(bar, BorderLayout.SOUTH);
      topObjectivesPanel.add(row);
      topObjectivesPanel.add(Box.createVerticalStrut(6));
    }
  }

  private double computeObjectiveProgress(
      Objectif objectif, Map<Long, List<Jalon>> milestonesByObjective) {
    if (objectif.statut() == ObjectifStatut.ATTEINT) return 100.0;
    List<Jalon> milestones = milestonesByObjective.getOrDefault(objectif.id(), List.of());
    return ProgressionCalculator.milestoneProgress(milestones);
  }

  private void renderWeeklyJournal(WeeklyJournalAggregator.WeeklySummary summary) {
    Locale locale = Messages.locale();
    int weekNum = summary.weekStart().get(WeekFields.of(locale).weekOfWeekBasedYear());
    DateTimeFormatter shortFmt = DateTimeFormatter.ofPattern("d MMM", locale);
    weekTitleLabel.setText(
        Messages.format(
            "dashboard.journal.week",
            weekNum,
            summary.weekStart().format(shortFmt),
            summary.weekEnd().format(shortFmt)));
    weekSummaryLabel.setText(
        Messages.format(
            "dashboard.journal.summary",
            summary.totalCompletedChallenges(),
            summary.totalCompletedMilestones(),
            WeeklyJournalAggregator.formatMinutes(summary.totalMinutes())));

    if (selectedDay.isBefore(summary.weekStart()) || selectedDay.isAfter(summary.weekEnd())) {
      LocalDate today = LocalDate.now();
      selectedDay =
          (!today.isBefore(summary.weekStart()) && !today.isAfter(summary.weekEnd()))
              ? today
              : summary.weekStart();
    }

    TemplateStyle style = AppThemePalette.currentStyle();
    AppThemePalette.Palette palette = AppThemePalette.forStyle(style);
    DateTimeFormatter dayShortFmt = DateTimeFormatter.ofPattern("EEE", locale);
    LocalDate today = LocalDate.now();

    weekStripPanel.removeAll();
    WeeklyJournalAggregator.DayEntry activeEntry = null;
    for (WeeklyJournalAggregator.DayEntry entry : summary.days()) {
      boolean isSelected = entry.date().equals(selectedDay);
      if (isSelected) activeEntry = entry;
      boolean isToday = entry.date().equals(today);

      JPanel tile = new JPanel();
      tile.setLayout(new BoxLayout(tile, BoxLayout.Y_AXIS));
      tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
      tile.setBackground(isSelected ? mix(palette.surface(), palette.accent(), 0.14) : palette.canvas());
      tile.setBorder(AppThemePalette.cardBorder(style, isSelected, 8, 8, 8, 8));

      JLabel dayName = new JLabel(capitalize(entry.date().format(dayShortFmt)));
      dayName.setAlignmentX(CENTER_ALIGNMENT);
      dayName.setFont(dayName.getFont().deriveFont(Font.BOLD, 11f));
      dayName.setForeground(isSelected || isToday ? palette.accent() : palette.muted());

      JLabel dayNumber = new JLabel(String.valueOf(entry.date().getDayOfMonth()));
      dayNumber.setAlignmentX(CENTER_ALIGNMENT);
      dayNumber.setFont(dayNumber.getFont().deriveFont(Font.BOLD, 17f));

      String pillText;
      Color pillColor;
      if (entry.activityCount() == 0) {
        pillText = "—";
        pillColor = palette.muted();
      } else if (entry.totalMinutes() > 0) {
        pillText =
            entry.activityCount()
                + " · "
                + WeeklyJournalAggregator.formatMinutes(entry.totalMinutes());
        pillColor = COLOR_DONE;
      } else {
        pillText = entry.activityCount() + " ✓";
        pillColor = COLOR_DONE;
      }
      JLabel badge = new JLabel(pillText);
      badge.setAlignmentX(CENTER_ALIGNMENT);
      badge.setFont(badge.getFont().deriveFont(Font.BOLD, 10.5f));
      badge.setForeground(pillColor);

      tile.add(dayName);
      tile.add(Box.createVerticalStrut(3));
      tile.add(dayNumber);
      tile.add(Box.createVerticalStrut(4));
      tile.add(badge);

      LocalDate clickedDate = entry.date();
      tile.addMouseListener(
          new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent event) {
              selectedDay = clickedDate;
              renderWeeklyJournal(summary);
              revalidate();
              repaint();
            }
          });
      weekStripPanel.add(tile);
    }

    DateTimeFormatter fullDayFmt = DateTimeFormatter.ofPattern("EEEE d MMMM", locale);
    selectedDayHeading.setText(
        Messages.format("dashboard.journal.day.title", selectedDay.format(fullDayFmt)));

    selectedDayTimeline.removeAll();
    if (activeEntry == null || activeEntry.items().isEmpty()) {
      JLabel empty = new JLabel(Messages.get("dashboard.journal.day.empty"));
      empty.setForeground(palette.muted());
      empty.setBorder(BorderFactory.createEmptyBorder(8, 4, 8, 4));
      selectedDayTimeline.add(empty);
      return;
    }

    for (WeeklyJournalAggregator.ActivityItem item : activeEntry.items()) {
      JPanel row = new JPanel(new BorderLayout(10, 0));
      row.setOpaque(false);
      row.setAlignmentX(LEFT_ALIGNMENT);
      row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
      row.setBorder(
          BorderFactory.createCompoundBorder(
              BorderFactory.createMatteBorder(0, 0, 1, 0, palette.border()),
              BorderFactory.createEmptyBorder(6, 4, 6, 4)));

      JLabel kindPill = new JLabel(kindLabel(item.kind()));
      kindPill.setFont(kindPill.getFont().deriveFont(Font.BOLD, 10.5f));
      Color kindColor = kindColor(item.kind(), palette);
      kindPill.setForeground(kindColor);
      kindPill.setOpaque(true);
      kindPill.setBackground(
          new Color(kindColor.getRed(), kindColor.getGreen(), kindColor.getBlue(), 30));
      kindPill.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));

      String text =
          item.context() == null || item.context().isBlank()
              ? item.title()
              : item.title() + "  ·  " + item.context();
      JLabel label = new JLabel(text);

      JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
      left.setOpaque(false);
      left.add(kindPill);
      left.add(label);
      row.add(left, BorderLayout.CENTER);

      if (item.minutesSpent() != null && item.minutesSpent() > 0) {
        JLabel dur = new JLabel(WeeklyJournalAggregator.formatMinutes(item.minutesSpent()));
        dur.setForeground(palette.muted());
        dur.setFont(dur.getFont().deriveFont(Font.BOLD, 11.5f));
        row.add(dur, BorderLayout.EAST);
      }
      selectedDayTimeline.add(row);
    }
  }

  private static String kindLabel(WeeklyJournalAggregator.ActivityKind kind) {
    return switch (kind) {
      case CHALLENGE_RESOLVED -> Messages.get("dashboard.journal.kind.resolved");
      case STEP_LOGGED -> Messages.get("dashboard.journal.kind.step");
      case MILESTONE_DONE -> Messages.get("dashboard.journal.kind.milestone");
    };
  }

  private static Color kindColor(
      WeeklyJournalAggregator.ActivityKind kind, AppThemePalette.Palette palette) {
    return switch (kind) {
      case CHALLENGE_RESOLVED -> COLOR_DONE;
      case STEP_LOGGED -> palette.accent();
      case MILESTONE_DONE -> COLOR_IN_PROGRESS;
    };
  }

  private static Color mix(Color base, Color accent, double ratio) {
    return new Color(
        (int) Math.round(base.getRed() * (1 - ratio) + accent.getRed() * ratio),
        (int) Math.round(base.getGreen() * (1 - ratio) + accent.getGreen() * ratio),
        (int) Math.round(base.getBlue() * (1 - ratio) + accent.getBlue() * ratio));
  }

  private static String capitalize(String value) {
    if (value == null || value.isEmpty()) return "";
    return value.substring(0, 1).toUpperCase(Messages.locale()) + value.substring(1);
  }

  private void updateAvatarIcon() {
    Color accent = AppThemePalette.currentPalette().accent();
    avatarLabel.setIcon(
        AvatarHelper.createCircularIcon(avatarImage, initials(currentProfileName), accent, 52));
  }

  private static String initials(String name) {
    if (name == null || name.isBlank()) return "?";
    String[] parts = name.trim().split("\\s+");
    if (parts.length == 0 || parts[0].isEmpty()) return "?";
    String first = parts[0].substring(0, 1);
    return parts.length == 1
        ? first.toUpperCase(Locale.ROOT)
        : (first + parts[parts.length - 1].substring(0, 1)).toUpperCase(Locale.ROOT);
  }

  private static String formatTodaySubtitle() {
    return Messages.format(
        "dashboard.date",
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Messages.locale())));
  }

  private JPanel metric(String title, String value, String caption) {
    TemplateStyle style = AppThemePalette.currentStyle();
    AppThemePalette.Palette palette = AppThemePalette.forStyle(style);
    JPanel panel = new JPanel(new BorderLayout());
    panel.setBackground(palette.surface());
    panel.setBorder(AppThemePalette.cardBorder(style, false, 16, 16, 14, 16));
    panel.getAccessibleContext().setAccessibleName(title + " : " + value + ", " + caption);

    JLabel heading = new JLabel(title);
    heading.setForeground(palette.muted());
    panel.add(heading, BorderLayout.NORTH);

    JLabel number = new JLabel(value);
    number.setFont(number.getFont().deriveFont(Font.BOLD, 30f));
    number.setBorder(BorderFactory.createEmptyBorder(8, 0, 6, 0));
    panel.add(number, BorderLayout.CENTER);

    JLabel detail = new JLabel(caption);
    detail.setForeground(palette.muted());
    panel.add(detail, BorderLayout.SOUTH);
    return panel;
  }

  private Throwable rootCause(Throwable exception) {
    Throwable current = exception;
    while (current.getCause() != null) current = current.getCause();
    return current;
  }

  private record DashboardSnapshot(
      String profileName,
      List<Defi> challenges,
      Set<Long> focusedIds,
      List<Objectif> objectives,
      Map<Long, List<Jalon>> milestonesByObjective,
      WeeklyJournalAggregator.WeeklySummary weeklySummary,
      BufferedImage avatarImage) {}

  private static final class DashboardContentPanel extends JPanel implements Scrollable {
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
}
