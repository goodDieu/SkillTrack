package com.skilltrack.ui;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;

/**
 * Stacks the visible children from top to bottom, each one as wide as the container and as tall as
 * it asks to be at that width, with a fixed gap. Unlike a {@code BoxLayout} with a maximum height
 * fixed when the screen is built, a card whose text wraps onto more lines in a narrow window grows
 * instead of being cut; unlike a {@code GridBagLayout}, a child wider than the container does not
 * make every child fall back to its minimum size.
 */
final class ColumnLayout implements LayoutManager {
  private final int gap;

  ColumnLayout(int gap) {
    this.gap = gap;
  }

  @Override
  public void addLayoutComponent(String name, Component component) {}

  @Override
  public void removeLayoutComponent(Component component) {}

  @Override
  public Dimension preferredLayoutSize(Container parent) {
    return size(parent, true);
  }

  @Override
  public Dimension minimumLayoutSize(Container parent) {
    return size(parent, false);
  }

  private Dimension size(Container parent, boolean preferred) {
    synchronized (parent.getTreeLock()) {
      Insets insets = parent.getInsets();
      int width = 0;
      int height = 0;
      boolean first = true;
      for (Component child : parent.getComponents()) {
        if (!child.isVisible()) continue;
        Dimension d = preferred ? child.getPreferredSize() : child.getMinimumSize();
        width = Math.max(width, d.width);
        height += (first ? 0 : gap) + d.height;
        first = false;
      }
      return new Dimension(width + insets.left + insets.right, height + insets.top + insets.bottom);
    }
  }

  @Override
  public void layoutContainer(Container parent) {
    synchronized (parent.getTreeLock()) {
      Insets insets = parent.getInsets();
      int width = Math.max(0, parent.getWidth() - insets.left - insets.right);
      // Give every child its width first: the preferred height of wrapped text depends on it.
      for (Component child : parent.getComponents()) {
        if (child.isVisible() && child.getWidth() != width) {
          child.setSize(width, Math.max(child.getHeight(), 1));
          child.doLayout();
        }
      }
      int y = insets.top;
      for (Component child : parent.getComponents()) {
        if (!child.isVisible()) continue;
        int height = child.getPreferredSize().height;
        child.setBounds(insets.left, y, width, height);
        y += height + gap;
      }
    }
  }
}
