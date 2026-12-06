package com.skilltrack.ui;

import java.awt.Dimension;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;

/**
 * Body of a screen that scrolls vertically only. The panel always takes the width of the viewport,
 * so a component whose preferred width is larger (a long message, a wide text area, the vertical
 * scroll bar appearing) is laid out narrower instead of adding a horizontal scroll bar.
 */
final class ViewportWidthPanel extends JPanel implements Scrollable {
  static final int UNIT_INCREMENT = 18;

  ViewportWidthPanel() {
    super();
  }

  ViewportWidthPanel(LayoutManager layout) {
    super(layout);
  }

  /** Wraps {@code body} in a borderless, transparent scroll pane without horizontal scroll bar. */
  static JScrollPane verticalScroll(JComponent body) {
    JScrollPane scroll = new JScrollPane(body);
    scroll.setBorder(BorderFactory.createEmptyBorder());
    scroll.setOpaque(false);
    scroll.getViewport().setOpaque(false);
    scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    scroll.getVerticalScrollBar().setUnitIncrement(UNIT_INCREMENT);
    return scroll;
  }

  @Override
  public Dimension getPreferredScrollableViewportSize() {
    return getPreferredSize();
  }

  @Override
  public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
    return UNIT_INCREMENT;
  }

  @Override
  public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
    return Math.max(visibleRect.height - UNIT_INCREMENT, UNIT_INCREMENT);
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
