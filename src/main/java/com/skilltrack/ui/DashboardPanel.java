package com.skilltrack.ui;

import com.skilltrack.controller.AppController;
import com.skilltrack.model.Defi;
import com.skilltrack.model.Utilisateur;
import com.skilltrack.service.UtilisateurService;
import java.awt.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import javax.swing.*;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.renderer.category.LineAndShapeRenderer;
import org.jfree.data.category.DefaultCategoryDataset;

public final class DashboardPanel extends JPanel {
  private final UtilisateurService utilisateurService;
  private JLabel greetingTitle;
  private JPanel metricCards;
  private JPanel recent;
  private JPanel list;
  private JPanel focus;

  public DashboardPanel(AppController controller, UtilisateurService utilisateurService) {
    this.utilisateurService = utilisateurService;
    setOpaque(false);
    setLayout(new BorderLayout(0, 20));

    JPanel header = new JPanel(new BorderLayout());
    JPanel greeting = new JPanel();
    greeting.setLayout(new BoxLayout(greeting, BoxLayout.Y_AXIS));
    String profileName =
        utilisateurService
            .findActive()
            .map(Utilisateur::nom)
            .orElse(Messages.get("dashboard.progress"));
    greetingTitle = new JLabel(Messages.format("dashboard.greeting", profileName));
    greetingTitle.setFont(greetingTitle.getFont().deriveFont(Font.BOLD, 26f));
    JLabel subtitle =
        new JLabel(
            Messages.format(
                "dashboard.date",
                LocalDate.now()
                    .format(DateTimeFormatter.ofPattern("EEEE d MMMM", Messages.locale()))));
    subtitle.getAccessibleContext().setAccessibleName(subtitle.getText());
    subtitle.setForeground(UIManager.getColor("Label.disabledForeground"));
    greeting.add(greetingTitle);
    greeting.add(Box.createVerticalStrut(4));
    greeting.add(subtitle);
    header.add(greeting, BorderLayout.WEST);
    add(header, BorderLayout.NORTH);

    long userId =
        utilisateurService
            .findActive()
            .orElseThrow(() -> new IllegalStateException("Aucun profil actif"))
            .id();
    List<Defi> challenges = controller.defiService().findAll(userId);
    long active =
        challenges.stream()
            .filter(defi ->
                defi.statut().name().equals("OUVERT") || defi.statut().name().equals("EN_COURS"))
            .count();
    long resolved =
        challenges.stream().filter(defi -> defi.statut().name().equals("RÉSOLU")).count();
    int resolution = challenges.isEmpty() ? 0 : (int) (resolved * 100.0 / challenges.size());
    LocalDateTime weekStart =
        LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay();
    LocalDateTime weekEnd = weekStart.plusWeeks(1);
    long resolvedThisWeek =
        challenges.stream()
            .filter(defi ->
                defi.dateResolution()
                    .filter(date -> !date.isBefore(weekStart) && date.isBefore(weekEnd))
                    .isPresent())
            .count();

    metricCards = new JPanel(new GridLayout(1, 4, 12, 12));
    metricCards.setOpaque(false);
    metricCards.getAccessibleContext().setAccessibleName(Messages.get("dashboard.metrics"));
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
            String.valueOf(resolvedThisWeek),
            Messages.get("dashboard.week.caption")));
    metricCards.add(
        metric(
            Messages.get("dashboard.rate"),
            resolution + " %",
            Messages.get("dashboard.rate.caption")));

    JPanel center = new JPanel(new BorderLayout(16, 16));
    center.setOpaque(false);
    center.add(metricCards, BorderLayout.NORTH);
    center.add(buildLowerSection(challenges), BorderLayout.CENTER);
    add(center, BorderLayout.CENTER);
  }

  void refreshProfileName() {
    String name =
        utilisateurService
            .findActive()
            .map(Utilisateur::nom)
            .orElse(Messages.get("dashboard.progress"));
    greetingTitle.setText(Messages.format("dashboard.greeting", name));
  }

  void refreshThemeColors() {
    Color surface = UIManager.getColor("Panel.background");
    Color border = UIManager.getColor("Component.borderColor");
    recent.setBackground(surface);
    list.setBackground(surface);
    for (Component component : list.getComponents()) {
      if (component instanceof JPanel row) {
        row.setBackground(surface);
        row.setBorder(
            BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, border),
                BorderFactory.createEmptyBorder(12, 10, 12, 10)));
      }
    }
    focus.setBackground(surface);
    recent.setBorder(sectionBorder(Messages.get("dashboard.recent")));
    focus.setBorder(sectionBorder(Messages.get("dashboard.weekly")));
    for (Component component : metricCards.getComponents()) {
      if (component instanceof JPanel card) {
        card.setBackground(surface);
        card.setBorder(
            BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(border),
                BorderFactory.createEmptyBorder(18, 18, 16, 18)));
      }
    }
  }

  private JPanel buildLowerSection(List<Defi> challenges) {
    JPanel lower = new JPanel(new GridLayout(1, 2, 16, 16));
    lower.setOpaque(false);
    lower.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));

    recent = new JPanel(new BorderLayout(0, 10));
    recent.setBackground(UIManager.getColor("Panel.background"));
    recent.setBorder(sectionBorder(Messages.get("dashboard.recent")));
    recent.getAccessibleContext().setAccessibleName(Messages.get("dashboard.recent.accessible"));
    list = new JPanel();
    list.setBackground(UIManager.getColor("Panel.background"));
    list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
    if (challenges.isEmpty()) {
      JLabel empty = new JLabel(Messages.get("dashboard.empty"));
      empty.setBorder(BorderFactory.createEmptyBorder(12, 8, 12, 8));
      list.add(empty);
    } else {
      challenges.stream()
          .limit(5)
          .forEach(challenge -> {
            JPanel row = new JPanel(new BorderLayout());
            row.setBackground(UIManager.getColor("Panel.background"));
            row.setBorder(
                BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(
                        0, 0, 1, 0, UIManager.getColor("Component.borderColor")),
                    BorderFactory.createEmptyBorder(12, 10, 12, 10)));
            JLabel name = new JLabel(challenge.titre());
            JLabel status = new JLabel(challenge.statut().name().replace('_', ' ').toLowerCase());
            status.setForeground(UIManager.getColor("Label.disabledForeground"));
            row.add(name, BorderLayout.WEST);
            row.add(status, BorderLayout.EAST);
            list.add(row);
          });
    }
    recent.add(list, BorderLayout.CENTER);

    focus = new JPanel(new BorderLayout(0, 10));
    focus.setBackground(UIManager.getColor("Panel.background"));
    focus.setBorder(sectionBorder(Messages.get("dashboard.weekly")));
    focus.getAccessibleContext().setAccessibleName(Messages.get("dashboard.week.accessible.title"));
    focus.add(buildWeeklyChart(challenges), BorderLayout.CENTER);

    lower.add(recent);
    lower.add(focus);
    return lower;
  }

  private JPanel buildWeeklyChart(List<Defi> challenges) {
    DefaultCategoryDataset dataset = new DefaultCategoryDataset();
    LocalDate today = LocalDate.now();
    LocalDate start = today.minusDays(6);
    List<Defi> resolved =
        challenges.stream().filter(defi -> defi.dateResolution().isPresent()).toList();
    for (int i = 0; i < 7; i++) {
      LocalDate date = start.plusDays(i);
      long total =
          resolved.stream()
              .filter(defi -> defi.dateResolution().orElseThrow().toLocalDate().equals(date))
              .count();
      dataset.addValue(
          total,
          Messages.get("dashboard.chart.series"),
          date.format(DateTimeFormatter.ofPattern("EE", Messages.locale())));
    }

    if (resolved.stream()
        .noneMatch(defi -> {
          LocalDate resolutionDate = defi.dateResolution().orElseThrow().toLocalDate();
          return !resolutionDate.isBefore(start) && !resolutionDate.isAfter(today);
        })) {
      JPanel empty = new JPanel();
      empty.setOpaque(false);
      empty.setLayout(new BoxLayout(empty, BoxLayout.Y_AXIS));
      JLabel message = new JLabel(Messages.get("dashboard.week.empty"));
      message.setForeground(UIManager.getColor("Label.disabledForeground"));
      message.setAlignmentX(Component.CENTER_ALIGNMENT);
      empty.add(Box.createVerticalGlue());
      empty.add(message);
      empty.add(Box.createVerticalGlue());
      empty.getAccessibleContext().setAccessibleName(Messages.get("dashboard.week.accessible"));
      return empty;
    }

    JFreeChart chart =
        ChartFactory.createLineChart(
            Messages.get("dashboard.chart.series"),
            Messages.get("dashboard.chart.day"),
            null,
            dataset,
            org.jfree.chart.plot.PlotOrientation.VERTICAL,
            false,
            false,
            false);
    chart.setBackgroundPaint(UIManager.getColor("Panel.background"));
    CategoryPlot plot = chart.getCategoryPlot();
    plot.setBackgroundPaint(UIManager.getColor("Panel.background"));
    plot.setOutlineVisible(false);
    plot.setRangeGridlinePaint(UIManager.getColor("Component.borderColor"));
    plot.setDomainGridlinesVisible(false);
    LineAndShapeRenderer renderer = new LineAndShapeRenderer();
    renderer.setSeriesPaint(0, new Color(99, 91, 255));
    renderer.setSeriesStroke(0, new BasicStroke(2.5f));
    renderer.setSeriesShapesVisible(0, true);
    plot.setRenderer(renderer);
    chart
        .getCategoryPlot()
        .getDomainAxis()
        .setTickLabelFont(
            chart.getCategoryPlot().getDomainAxis().getTickLabelFont().deriveFont(11f));

    ChartPanel chartPanel = new ChartPanel(chart);
    chartPanel.setOpaque(false);
    chartPanel.setBackground(UIManager.getColor("Panel.background"));
    chartPanel.setBorder(BorderFactory.createEmptyBorder(4, 8, 8, 8));
    chartPanel.setMouseWheelEnabled(false);
    chartPanel.getAccessibleContext().setAccessibleName(Messages.get("dashboard.chart.accessible"));
    return chartPanel;
  }

  private javax.swing.border.Border sectionBorder(String title) {
    return BorderFactory.createCompoundBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")),
            BorderFactory.createEmptyBorder(8, 10, 10, 10)),
        BorderFactory.createTitledBorder(BorderFactory.createEmptyBorder(0, 8, 0, 0), title));
  }

  private JPanel metric(String title, String value, String caption) {
    JPanel panel = new JPanel(new BorderLayout());
    panel.setBackground(UIManager.getColor("Panel.background"));
    panel.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")),
            BorderFactory.createEmptyBorder(18, 18, 16, 18)));
    panel.getAccessibleContext().setAccessibleName(title + " : " + value + ", " + caption);

    JLabel heading = new JLabel(title);
    heading.setForeground(UIManager.getColor("Label.disabledForeground"));
    panel.add(heading, BorderLayout.NORTH);

    JLabel number = new JLabel(value);
    number.setFont(number.getFont().deriveFont(Font.BOLD, 34f));
    number.setBorder(BorderFactory.createEmptyBorder(10, 0, 8, 0));
    panel.add(number, BorderLayout.CENTER);

    JLabel detail = new JLabel(caption);
    detail.setForeground(UIManager.getColor("Label.disabledForeground"));
    panel.add(detail, BorderLayout.SOUTH);
    return panel;
  }
}
