package com.skilltrack.ui;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

/**
 * Left-aligned flow of controls that goes on to a new line when the width runs out, and reports the
 * height of all its lines. A plain {@link FlowLayout} asks for a single line, which widens the
 * screen (horizontal scroll bar) or hides the last controls.
 */
final class WrapLayout extends FlowLayout {
  private transient int lastWidth = -1;

  WrapLayout(int gap) {
    super(FlowLayout.LEFT, gap, DesignTokens.SPACE_XS);
    setAlignOnBaseline(true);
  }

  @Override
  public Dimension preferredLayoutSize(Container target) {
    return layoutSize(target, true);
  }

  @Override
  public Dimension minimumLayoutSize(Container target) {
    Dimension minimum = layoutSize(target, false);
    minimum.width -= getHgap() + 1;
    return minimum;
  }

  private Dimension layoutSize(Container target, boolean preferred) {
    synchronized (target.getTreeLock()) {
      int targetWidth = availableWidth(target);
      Insets insets = target.getInsets();
      int hgap = getHgap();
      // Same line width as FlowLayout.layoutContainer, so that both break at the same place.
      int maxWidth = targetWidth - insets.left - insets.right - 2 * hgap;
      int vgap = getVgap();
      Dimension size = new Dimension(0, 0);
      int rowWidth = 0;
      int rowHeight = 0;
      for (Component component : target.getComponents()) {
        if (!component.isVisible()) continue;
        Dimension d = preferred ? component.getPreferredSize() : component.getMinimumSize();
        if (rowWidth > 0 && rowWidth + hgap + d.width > maxWidth) {
          addRow(size, rowWidth, rowHeight, vgap);
          rowWidth = 0;
          rowHeight = 0;
        }
        if (rowWidth > 0) rowWidth += hgap;
        rowWidth += d.width;
        rowHeight = Math.max(rowHeight, d.height);
      }
      addRow(size, rowWidth, rowHeight, vgap);
      size.width =
          Math.min(size.width, Math.max(maxWidth, 0)) + insets.left + insets.right + 2 * hgap;
      size.height += insets.top + insets.bottom + 2 * vgap;
      return size;
    }
  }

  /**
   * Once the container has its real width, the number of lines may differ from the first estimate:
   * the layout is then asked again so that the height follows.
   */
  @Override
  public void layoutContainer(Container target) {
    super.layoutContainer(target);
    int width = target.getWidth();
    if (width == lastWidth) return;
    lastWidth = width;
    int wanted = preferredLayoutSize(target).height;
    if (target.getHeight() > 0 && wanted != target.getHeight()) {
      SwingUtilities.invokeLater(() -> {
        if (target instanceof javax.swing.JComponent component) component.revalidate();
      });
    }
  }

  /** Width of the container once laid out, or of the nearest sized ancestor before that. */
  private static int availableWidth(Container target) {
    Container container = target;
    while (container.getWidth() == 0 && container.getParent() != null) {
      container = container.getParent();
    }
    int width = container.getWidth();
    if (width == 0) return Integer.MAX_VALUE / 2;
    if (container != target
        && SwingUtilities.getAncestorOfClass(JScrollPane.class, target) instanceof JScrollPane s) {
      width = Math.min(width, s.getViewport().getWidth());
    }
    return width;
  }

  private static void addRow(Dimension size, int rowWidth, int rowHeight, int vgap) {
    size.width = Math.max(size.width, rowWidth);
    if (size.height > 0 && rowHeight > 0) size.height += vgap;
    size.height += rowHeight;
  }
}
