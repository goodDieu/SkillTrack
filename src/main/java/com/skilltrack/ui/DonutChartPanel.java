package com.skilltrack.ui;

import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.util.List;
import javax.swing.*;

/**
 * Anti-aliased Java2D Donut chart component with centered KPI percentage and clean color-coded
 * legend synchronized with {@link AppThemePalette}.
 */
public final class DonutChartPanel extends JPanel {
  private final DonutCanvas canvas = new DonutCanvas();
  private final JPanel legendPanel = new JPanel();
  private List<Slice> slices = List.of();
  private String centerValue = "0 %";
  private String centerCaption = "";

  public DonutChartPanel() {
    setOpaque(false);
    setLayout(new BorderLayout(16, 0));

    legendPanel.setOpaque(false);
    legendPanel.setLayout(new BoxLayout(legendPanel, BoxLayout.Y_AXIS));

    JPanel legendWrapper = new JPanel(new GridBagLayout());
    legendWrapper.setOpaque(false);
    legendWrapper.add(legendPanel);

    add(canvas, BorderLayout.WEST);
    add(legendWrapper, BorderLayout.CENTER);
  }

  public void setData(List<Slice> slices, String centerValue, String centerCaption) {
    this.slices = slices == null ? List.of() : List.copyOf(slices);
    this.centerValue = centerValue == null ? "0 %" : centerValue;
    this.centerCaption = centerCaption == null ? "" : centerCaption;
    canvas.update(this.slices, this.centerValue, this.centerCaption);
    rebuildLegend();
    revalidate();
    repaint();
  }

  public void refreshThemeColors() {
    rebuildLegend();
    canvas.repaint();
    repaint();
  }

  private void rebuildLegend() {
    AppThemePalette.Palette palette = AppThemePalette.currentPalette();
    legendPanel.removeAll();
    if (slices.isEmpty()) {
      JLabel empty = new JLabel(Messages.get("dashboard.donut.empty"));
      empty.setForeground(palette.muted());
      legendPanel.add(empty);
      return;
    }
    for (int i = 0; i < slices.size(); i++) {
      Slice slice = slices.get(i);
      JPanel row = new JPanel(new BorderLayout(10, 0));
      row.setOpaque(false);
      row.setMaximumSize(new Dimension(260, 26));
      row.setAlignmentX(LEFT_ALIGNMENT);

      JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
      left.setOpaque(false);
      left.add(new ColorDot(slice.color()));
      JLabel name = new JLabel(slice.label());
      name.setForeground(palette.text());
      name.setFont(name.getFont().deriveFont(Font.PLAIN, 12.5f));
      left.add(name);

      JLabel count = new JLabel(String.valueOf(Math.round(slice.value())));
      count.setForeground(palette.muted());
      count.setFont(count.getFont().deriveFont(Font.BOLD, 12.5f));

      row.add(left, BorderLayout.WEST);
      row.add(count, BorderLayout.EAST);
      legendPanel.add(row);
      if (i < slices.size() - 1) {
        legendPanel.add(Box.createVerticalStrut(6));
      }
    }
  }

  public record Slice(String label, double value, Color color) {}

  private static final class ColorDot extends JComponent {
    private final Color color;

    ColorDot(Color color) {
      this.color = color == null ? Color.GRAY : color;
      setPreferredSize(new Dimension(10, 10));
      setMinimumSize(new Dimension(10, 10));
      setMaximumSize(new Dimension(10, 10));
      setOpaque(false);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics.create();
      try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(color);
        g.fill(new Ellipse2D.Double(1, 1, 8, 8));
      } finally {
        g.dispose();
      }
    }
  }

  private static final class DonutCanvas extends JComponent {
    private List<Slice> slices = List.of();
    private String centerValue = "0 %";
    private String centerCaption = "";

    DonutCanvas() {
      setPreferredSize(new Dimension(146, 146));
      setMinimumSize(new Dimension(126, 126));
      setOpaque(false);
    }

    void update(List<Slice> slices, String centerValue, String centerCaption) {
      this.slices = slices;
      this.centerValue = centerValue;
      this.centerCaption = centerCaption;
      repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics.create();
      try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(
            RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int size = Math.min(getWidth(), getHeight());
        float thickness = Math.max(14f, size * 0.16f);
        double pad = thickness / 2.0 + 4.0;
        double diameter = Math.max(24.0, size - pad * 2.0);
        double x = (getWidth() - diameter) / 2.0;
        double y = (getHeight() - diameter) / 2.0;

        AppThemePalette.Palette palette = AppThemePalette.currentPalette();
        g.setStroke(new BasicStroke(thickness, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        g.setColor(
            new Color(
                palette.border().getRed(),
                palette.border().getGreen(),
                palette.border().getBlue(),
                palette.dark() ? 140 : 115));
        g.draw(new Ellipse2D.Double(x, y, diameter, diameter));

        double total = slices.stream().mapToDouble(slice -> Math.max(0.0, slice.value())).sum();
        if (total > 0.0) {
          double startAngle = 90.0;
          long nonZeroCount = slices.stream().filter(s -> s.value() > 0.0).count();
          double gap = nonZeroCount > 1 ? 2.5 : 0.0;
          for (Slice slice : slices) {
            if (slice.value() <= 0.0) continue;
            double sweep = (slice.value() / total) * 360.0;
            double drawnSweep = Math.max(1.0, sweep - gap);
            g.setColor(slice.color());
            g.draw(new Arc2D.Double(x, y, diameter, diameter, startAngle, -drawnSweep, Arc2D.OPEN));
            startAngle -= sweep;
          }
        }

        // Centered KPI percentage & caption
        g.setColor(palette.text());
        Font valueFont =
            new Font(Font.SANS_SERIF, Font.BOLD, Math.max(18, Math.round(size * 0.17f)));
        g.setFont(valueFont);
        FontMetrics vfm = g.getFontMetrics();
        int vx = (getWidth() - vfm.stringWidth(centerValue)) / 2;
        int vy = getHeight() / 2 + (centerCaption.isBlank() ? vfm.getAscent() / 3 : 2);
        g.drawString(centerValue, vx, vy);

        if (!centerCaption.isBlank()) {
          g.setColor(palette.muted());
          Font capFont =
              new Font(Font.SANS_SERIF, Font.PLAIN, Math.max(10, Math.round(size * 0.08f)));
          g.setFont(capFont);
          FontMetrics cfm = g.getFontMetrics();
          int cx = (getWidth() - cfm.stringWidth(centerCaption)) / 2;
          int cy = vy + cfm.getHeight() + 1;
          g.drawString(centerCaption, cx, cy);
        }
      } finally {
        g.dispose();
      }
    }
  }
}
