package com.skilltrack.ui;

import java.awt.Dimension;
import java.awt.FontMetrics;
import javax.swing.JButton;

/**
 * Button that shows its work in progress: while busy it reads, for example, "Enregistrement…" and
 * cannot be pressed again. It keeps the width of its longer label, so the header does not move when
 * the text changes.
 */
final class BusyButton extends JButton {
  private final String idleText;
  private final String busyText;

  BusyButton(String idleText, String busyText) {
    super(idleText);
    this.idleText = idleText;
    this.busyText = busyText;
    getAccessibleContext().setAccessibleName(idleText);
  }

  void setBusy(boolean busy) {
    setText(busy ? busyText : idleText);
    setEnabled(!busy);
    getAccessibleContext().setAccessibleDescription(busy ? busyText : null);
  }

  boolean isBusy() {
    return busyText.equals(getText());
  }

  @Override
  public Dimension getPreferredSize() {
    Dimension size = super.getPreferredSize();
    if (isPreferredSizeSet() || getText() == null) return size;
    FontMetrics metrics = getFontMetrics(getFont());
    int current = metrics.stringWidth(getText());
    int widest = Math.max(metrics.stringWidth(idleText), metrics.stringWidth(busyText));
    return new Dimension(size.width + widest - current, size.height);
  }
}
