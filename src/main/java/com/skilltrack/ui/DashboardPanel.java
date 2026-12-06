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
 * Home screen: key figures, challenge and objective breakdowns, priority objectives and the weekly
 * activity journal.
 */
public final class DashboardPanel extends JPanel {

  private final AppController controller;
  private final UtilisateurService utilisateurService;
  private final JLabel avatarLabel = new JLabel();
  private final JLabel greetingTitle;
  private final JLabel subtitle;
  private final JPanel focusBanner =
      new JPanel(new FlowLayout(FlowLayout.RIGHT, DesignTokens.SPACE_S, 0));
  private final JPanel metricCards =
      new JPanel(new GridLayout(1, 4, DesignTokens.SPACE_M, DesignTokens.SPACE_M));
  private final JPanel challengeDonutCard =
      UiComponents.card(new BorderLayout(0, DesignTokens.SPACE_M), DesignTokens.SPACE_L);
  private final DonutChartPanel challengeDonut = new DonutChartPanel();
  private final JPanel objectiveDonutCard =
      UiComponents.card(new BorderLayout(0, DesignTokens.SPACE_M), DesignTokens.SPACE_L);
  private final DonutChartPanel objectiveDonut = new DonutChartPanel();
  private final JPanel topObjectivesPanel = new JPanel();
  private final JPanel journalCard =
      UiComponents.card(new BorderLayout(0, DesignTokens.SPACE_M), DesignTokens.SPACE_L);
  private final JLabel weekTitleLabel = new JLabel();
  private final JLabel weekSummaryLabel = UiComponents.caption("");
  private final JPanel weekStripPanel =
      new JPanel(new GridLayout(1, 7, DesignTokens.SPACE_S, DesignTokens.SPACE_S));
  private final JLabel selectedDayHeading = new JLabel();
  private final UiComponents.InlineMessage statusMessage = new UiComponents.InlineMessage();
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
    setLayout(new BorderLayout(0, DesignTokens.SPACE_L));

    // Header: avatar, greeting and focused challenges
    JPanel header = new JPanel(new BorderLayout(DesignTokens.SPACE_M, 0));
    header.setOpaque(false);
    avatarLabel.setPreferredSize(new Dimension(48, 48));
    avatarLabel.setHorizontalAlignment(SwingConstants.CENTER);
    updateAvatarIcon();

    JPanel greeting = new JPanel();
    greeting.setOpaque(false);
    greeting.setLayout(new BoxLayout(greeting, BoxLayout.Y_AXIS));
    greetingTitle =
        UiComponents.pageTitle(
            Messages.format("dashboard.greeting", Messages.get("dashboard.progress")));
    subtitle = UiComponents.mutedBody(formatTodaySubtitle());
    subtitle.getAccessibleContext().setAccessibleName(subtitle.getText());
    greeting.add(greetingTitle);
    greeting.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
    greeting.add(subtitle);

    JPanel headerIdentity = new JPanel(new BorderLayout(DesignTokens.SPACE_M, 0));
    headerIdentity.setOpaque(false);
    headerIdentity.add(avatarLabel, BorderLayout.WEST);
    headerIdentity.add(greeting, BorderLayout.CENTER);
    focusBanner.setOpaque(false);
    focusBanner.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, -DesignTokens.SPACE_S));
    header.add(headerIdentity, BorderLayout.WEST);
    header.add(focusBanner, BorderLayout.EAST);
    JPanel top = new JPanel(new BorderLayout(0, DesignTokens.SPACE_S));
    top.setOpaque(false);
    top.add(header, BorderLayout.NORTH);
    top.add(statusMessage, BorderLayout.SOUTH);
    add(top, BorderLayout.NORTH);

    // Scrollable main body
    JPanel body = new DashboardContentPanel();
    body.setOpaque(false);
    body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

    metricCards.setOpaque(false);
    metricCards.setAlignmentX(LEFT_ALIGNMENT);
    metricCards.getAccessibleContext().setAccessibleName(Messages.get("dashboard.metrics"));

    JPanel donutsRow = new JPanel(new GridLayout(1, 2, DesignTokens.SPACE_M, DesignTokens.SPACE_M));
    donutsRow.setOpaque(false);
    donutsRow.setAlignmentX(LEFT_ALIGNMENT);
    buildChallengeDonutCard();
    buildObjectiveDonutCard();
    donutsRow.add(challengeDonutCard);
    donutsRow.add(objectiveDonutCard);

    buildJournalCard();
    journalCard.setAlignmentX(LEFT_ALIGNMENT);

    body.add(metricCards);
    body.add(Box.createVerticalStrut(DesignTokens.SPACE_M));
    body.add(donutsRow);
    body.add(Box.createVerticalStrut(DesignTokens.SPACE_M));
    body.add(journalCard);
    body.add(Box.createVerticalStrut(DesignTokens.SPACE_S));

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
    challengeDonutCard.add(
        UiComponents.sectionTitle(Messages.get("dashboard.donut.challenges")), BorderLayout.NORTH);
    JPanel donutHolder = new JPanel(new BorderLayout());
    donutHolder.setOpaque(false);
    donutHolder.add(challengeDonut, BorderLayout.NORTH);
    challengeDonutCard.add(donutHolder, BorderLayout.CENTER);
  }

  private void buildObjectiveDonutCard() {
    objectiveDonutCard.add(
        UiComponents.sectionTitle(Messages.get("dashboard.donut.objectives")), BorderLayout.NORTH);

    JPanel center = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
    center.setOpaque(false);
    center.add(objectiveDonut, BorderLayout.NORTH);

    topObjectivesPanel.setOpaque(false);
    topObjectivesPanel.setLayout(new BoxLayout(topObjectivesPanel, BoxLayout.Y_AXIS));
    center.add(topObjectivesPanel, BorderLayout.CENTER);
    objectiveDonutCard.add(center, BorderLayout.CENTER);
  }

  private void buildJournalCard() {
    JPanel topBar = new JPanel(new BorderLayout(DesignTokens.SPACE_M, DesignTokens.SPACE_S));
    topBar.setOpaque(false);

    JPanel titleAndSummary = new JPanel();
    titleAndSummary.setOpaque(false);
    titleAndSummary.setLayout(new BoxLayout(titleAndSummary, BoxLayout.Y_AXIS));
    titleAndSummary.add(UiComponents.sectionTitle(Messages.get("dashboard.journal.title")));
    titleAndSummary.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
    titleAndSummary.add(weekSummaryLabel);

    JPanel nav = UiComponents.flowRight(DesignTokens.SPACE_XS);
    JButton prevWeek =
        UiComponents.iconButton(
            AppIcon.Name.CHEVRON_LEFT, Messages.get("dashboard.journal.previous"));
    prevWeek.addActionListener(event -> shiftWeek(-1));
    weekTitleLabel.setFont(DesignTokens.bodyStrongFont());
    weekTitleLabel.setBorder(
        BorderFactory.createEmptyBorder(0, DesignTokens.SPACE_XS, 0, DesignTokens.SPACE_XS));
    JButton nextWeek =
        UiComponents.iconButton(AppIcon.Name.CHEVRON_RIGHT, Messages.get("dashboard.journal.next"));
    nextWeek.addActionListener(event -> shiftWeek(1));
    JButton thisWeek = new JButton(Messages.get("dashboard.journal.today"));
    thisWeek.addActionListener(event -> {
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

    JPanel timelineBox = new JPanel(new BorderLayout(0, DesignTokens.SPACE_S));
    timelineBox.setOpaque(false);
    selectedDayHeading.setFont(DesignTokens.bodyStrongFont());
    selectedDayTimeline.setOpaque(false);
    selectedDayTimeline.setLayout(new BoxLayout(selectedDayTimeline, BoxLayout.Y_AXIS));
    timelineBox.add(selectedDayHeading, BorderLayout.NORTH);
    timelineBox.add(selectedDayTimeline, BorderLayout.CENTER);

    JPanel body = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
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
              statusMessage.clear();
            } catch (Exception exception) {
              Throwable cause = rootCause(exception);
              statusMessage.error(
                  Messages.format(
                      "common.error.details",
                      Messages.get("challenge.error.load"),
                      cause.getMessage()));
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
            .filter(d ->
                snapshot.focusedIds().contains(d.id())
                    && (d.statut() == DefiStatut.OUVERT || d.statut() == DefiStatut.EN_COURS))
            .limit(3)
            .toList();
    if (focused.isEmpty()) return;

    focusBanner.add(UiComponents.caption(Messages.get("dashboard.focus.title")));
    for (Defi defi : focused) {
      String label =
          defi.titre().length() > 24 ? defi.titre().substring(0, 22).strip() + "..." : defi.titre();
      JLabel pill = UiComponents.neutralBadge(label);
      pill.setIcon(new AppIcon(AppIcon.Name.PIN, DesignTokens.muted(), 12));
      pill.setToolTipText(defi.titre());
      focusBanner.add(pill);
    }
  }

  private void renderMetrics(List<Defi> challenges) {
    long active =
        challenges.stream()
            .filter(
                defi -> defi.statut() == DefiStatut.OUVERT || defi.statut() == DefiStatut.EN_COURS)
            .count();
    long resolved = challenges.stream().filter(defi -> defi.statut() == DefiStatut.RÉSOLU).count();
    int resolution =
        challenges.isEmpty() ? 0 : (int) Math.round(resolved * 100.0 / challenges.size());
    LocalDate today = LocalDate.now();
    LocalDate windowStart = today.minusDays(6);
    long resolvedLastSevenDays =
        challenges.stream()
            .filter(defi ->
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
            Messages.format("common.percent", resolution),
            Messages.get("dashboard.rate.caption")));
  }

  private void renderChallengeDonut(List<Defi> challenges) {
    long todo = challenges.stream().filter(d -> d.statut() == DefiStatut.OUVERT).count();
    long doing = challenges.stream().filter(d -> d.statut() == DefiStatut.EN_COURS).count();
    long done = challenges.stream().filter(d -> d.statut() == DefiStatut.RÉSOLU).count();
    long total = todo + doing + done;
    int pct = total == 0 ? 0 : (int) Math.round(done * 100.0 / total);

    Color[] tones = DesignTokens.chartColors();
    challengeDonut.setData(
        List.of(
            new DonutChartPanel.Slice(Messages.get("kanban.column.todo"), todo, tones[2]),
            new DonutChartPanel.Slice(Messages.get("kanban.column.doing"), doing, tones[1]),
            new DonutChartPanel.Slice(Messages.get("kanban.column.done"), done, tones[0])),
        Messages.format("common.percent", pct),
        Messages.get("dashboard.donut.challenges.caption"));
  }

  private void renderObjectiveDonutAndBars(
      List<Objectif> objectives, Map<Long, List<Jalon>> milestonesByObjective) {
    List<Objectif> activeOrDone =
        objectives.stream().filter(o -> o.statut() != ObjectifStatut.ABANDONNÉ).toList();
    long planned = activeOrDone.stream().filter(o -> o.statut() == ObjectifStatut.PLANIFIÉ).count();
    long inProgress =
        activeOrDone.stream().filter(o -> o.statut() == ObjectifStatut.EN_COURS).count();
    long achieved = activeOrDone.stream().filter(o -> o.statut() == ObjectifStatut.ATTEINT).count();

    double avgProgress = 0.0;
    if (!activeOrDone.isEmpty()) {
      double sum = 0.0;
      for (Objectif objectif : activeOrDone) {
        sum += computeObjectiveProgress(objectif, milestonesByObjective);
      }
      avgProgress = sum / activeOrDone.size();
    }

    Color[] tones = DesignTokens.chartColors();
    objectiveDonut.setData(
        List.of(
            new DonutChartPanel.Slice(Messages.get("objective.status.planned"), planned, tones[2]),
            new DonutChartPanel.Slice(
                Messages.get("objective.status.inprogress"), inProgress, tones[1]),
            new DonutChartPanel.Slice(
                Messages.get("objective.status.reached"), achieved, tones[0])),
        Messages.format("common.percent", Math.round(avgProgress)),
        Messages.get("dashboard.donut.objectives.caption"));

    topObjectivesPanel.removeAll();
    JLabel sub = UiComponents.caption(Messages.get("dashboard.objectives.top"));
    sub.setFont(DesignTokens.captionStrongFont());
    sub.setAlignmentX(LEFT_ALIGNMENT);
    topObjectivesPanel.add(sub);
    topObjectivesPanel.add(Box.createVerticalStrut(DesignTokens.SPACE_S));

    List<Objectif> topThree =
        activeOrDone.stream()
            .sorted(
                Comparator.comparing((Objectif o) -> o.statut() == ObjectifStatut.ATTEINT)
                    .thenComparing(Comparator.comparingInt(Objectif::priorite).reversed())
                    .thenComparing(Objectif::dateCible))
            .limit(3)
            .toList();

    if (topThree.isEmpty()) {
      JLabel empty = UiComponents.mutedBody(Messages.get("dashboard.objectives.empty"));
      empty.setAlignmentX(LEFT_ALIGNMENT);
      topObjectivesPanel.add(empty);
      return;
    }

    LocalDate today = LocalDate.now();
    for (Objectif objectif : topThree) {
      int progress = (int) Math.round(computeObjectiveProgress(objectif, milestonesByObjective));
      JPanel row = new JPanel(new BorderLayout(DesignTokens.SPACE_S, DesignTokens.SPACE_XS));
      row.setOpaque(false);
      row.setAlignmentX(LEFT_ALIGNMENT);
      row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));

      JLabel name = new JLabel(objectif.titre());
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
      JLabel meta =
          UiComponents.caption(Messages.format("dashboard.objectives.meta", progress, badgeText));

      JProgressBar bar = new JProgressBar(0, 100);
      bar.setValue(progress);
      bar.setPreferredSize(new Dimension(100, 6));

      JPanel labels = new JPanel(new BorderLayout(DesignTokens.SPACE_S, 0));
      labels.setOpaque(false);
      labels.add(name, BorderLayout.CENTER);
      labels.add(meta, BorderLayout.EAST);

      row.add(labels, BorderLayout.NORTH);
      row.add(bar, BorderLayout.SOUTH);
      topObjectivesPanel.add(row);
      topObjectivesPanel.add(Box.createVerticalStrut(DesignTokens.SPACE_S));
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

    DateTimeFormatter dayShortFmt = DateTimeFormatter.ofPattern("EEE", locale);
    LocalDate today = LocalDate.now();

    weekStripPanel.removeAll();
    WeeklyJournalAggregator.DayEntry activeEntry = null;
    for (WeeklyJournalAggregator.DayEntry entry : summary.days()) {
      boolean isSelected = entry.date().equals(selectedDay);
      if (isSelected) activeEntry = entry;
      boolean isToday = entry.date().equals(today);

      UiComponents.Card tile = UiComponents.card(null, DesignTokens.SPACE_S);
      tile.setLayout(new BoxLayout(tile, BoxLayout.Y_AXIS));
      tile.setSelected(isSelected);
      tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
      if (isSelected) tile.setBackground(DesignTokens.accentSubtle());

      JLabel dayName = UiComponents.caption(capitalize(entry.date().format(dayShortFmt)));
      dayName.setAlignmentX(CENTER_ALIGNMENT);
      if (isToday) {
        dayName.setForeground(DesignTokens.accent());
        dayName.setFont(DesignTokens.captionStrongFont());
      }

      JLabel dayNumber = new JLabel(String.valueOf(entry.date().getDayOfMonth()));
      dayNumber.setAlignmentX(CENTER_ALIGNMENT);
      dayNumber.setFont(DesignTokens.sectionTitleFont());

      String activity;
      if (entry.activityCount() == 0) {
        activity = Messages.get("dashboard.journal.none");
      } else if (entry.totalMinutes() > 0) {
        activity =
            Messages.format(
                "dashboard.journal.count.time",
                entry.activityCount(),
                WeeklyJournalAggregator.formatMinutes(entry.totalMinutes()));
      } else {
        activity = Messages.format("dashboard.journal.count", entry.activityCount());
      }
      JLabel badge = UiComponents.caption(activity);
      badge.setAlignmentX(CENTER_ALIGNMENT);
      if (entry.activityCount() > 0) badge.setForeground(DesignTokens.text());

      tile.add(dayName);
      tile.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
      tile.add(dayNumber);
      tile.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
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
      JLabel empty = UiComponents.mutedBody(Messages.get("dashboard.journal.day.empty"));
      empty.setBorder(
          BorderFactory.createEmptyBorder(DesignTokens.SPACE_S, 0, DesignTokens.SPACE_S, 0));
      selectedDayTimeline.add(empty);
      return;
    }

    for (WeeklyJournalAggregator.ActivityItem item : activeEntry.items()) {
      JPanel row = new JPanel(new BorderLayout(DesignTokens.SPACE_M, 0));
      row.setOpaque(false);
      row.setAlignmentX(LEFT_ALIGNMENT);
      row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
      row.setBorder(
          BorderFactory.createCompoundBorder(
              BorderFactory.createMatteBorder(0, 0, 1, 0, DesignTokens.border()),
              BorderFactory.createEmptyBorder(DesignTokens.SPACE_S, 0, DesignTokens.SPACE_S, 0)));

      JLabel kindPill = UiComponents.neutralBadge(kindLabel(item.kind()));
      JLabel label = new JLabel(item.title());

      JPanel left = UiComponents.flowLeft(DesignTokens.SPACE_S);
      left.add(kindPill);
      left.add(label);
      if (item.context() != null && !item.context().isBlank()) {
        left.add(UiComponents.caption(item.context()));
      }
      row.add(left, BorderLayout.CENTER);

      if (item.minutesSpent() != null && item.minutesSpent() > 0) {
        row.add(
            UiComponents.caption(WeeklyJournalAggregator.formatMinutes(item.minutesSpent())),
            BorderLayout.EAST);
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
    JPanel panel = UiComponents.card(new BorderLayout(), DesignTokens.SPACE_M + 4);
    panel.getAccessibleContext().setAccessibleName(title + " : " + value + ", " + caption);
    panel.add(UiComponents.mutedBody(title), BorderLayout.NORTH);

    JLabel number = new JLabel(value);
    number.setFont(DesignTokens.metricFont());
    number.setBorder(
        BorderFactory.createEmptyBorder(DesignTokens.SPACE_S, 0, DesignTokens.SPACE_XS, 0));
    panel.add(number, BorderLayout.CENTER);
    panel.add(UiComponents.caption(caption), BorderLayout.SOUTH);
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
