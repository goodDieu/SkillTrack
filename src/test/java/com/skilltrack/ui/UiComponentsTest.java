package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Cursor;
import java.awt.event.MouseAdapter;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import org.junit.jupiter.api.Test;

class UiComponentsTest {
  @Test
  void globalCursorInstallerCoversControlsAddedAfterStartup() {
    UiComponents.installInteractiveCursors();
    JPanel root = new JPanel();
    JButton button = new JButton("Action");

    root.add(button);

    assertHandCursor(button);
  }

  @Test
  void assignsHandCursorToInteractiveComponentsIncludingLaterChildren() {
    JPanel root = new JPanel();
    JButton existingButton = new JButton("Action");
    JLabel clickableLabel = new JLabel("Link");
    clickableLabel.addMouseListener(new MouseAdapter() {});
    JTextField textField = new JTextField();
    root.add(existingButton);
    root.add(clickableLabel);
    root.add(textField);

    UiComponents.installInteractiveCursors(root);

    assertHandCursor(existingButton);
    assertHandCursor(clickableLabel);
    assertThat(textField.getCursor().getType()).isNotEqualTo(Cursor.HAND_CURSOR);

    JPanel addedLater = new JPanel();
    root.add(addedLater);
    JButton addedButton = new JButton("Later");
    addedLater.add(addedButton);

    assertHandCursor(addedButton);
  }

  private void assertHandCursor(java.awt.Component component) {
    assertThat(component.getCursor().getType()).isEqualTo(Cursor.HAND_CURSOR);
  }

  @Test
  void wrappingCaptionNeverWidensItsFormAndShowsEveryWordOnSeveralLines() throws Exception {
    javax.swing.SwingUtilities.invokeAndWait(() -> {
      javax.swing.JTextArea caption =
          UiComponents.wrappingCaption(
              "12 caractères minimum, avec majuscule, minuscule, chiffre et symbole.");
      assertThat(caption.getPreferredSize().width)
          .isLessThanOrEqualTo(UiComponents.WrappingCaption.HINT_WIDTH);
      caption.setSize(1000, 10);
      int oneLine = caption.getPreferredSize().height;
      caption.setSize(150, 10);
      assertThat(caption.getPreferredSize().height).isGreaterThan(oneLine);
      assertThat(caption.getText()).endsWith("symbole.");
    });
  }

  @Test
  void wrapLeftRowGrowsInsteadOfPushingControlsOutOfTheWindow() throws Exception {
    javax.swing.SwingUtilities.invokeAndWait(() -> {
      JPanel row = UiComponents.wrapLeft(8);
      for (int i = 0; i < 4; i++) {
        JButton button = new JButton("Bouton assez long " + i);
        row.add(button);
      }
      int buttonHeight = row.getComponent(0).getPreferredSize().height;
      row.setSize(300, 10);
      row.doLayout();
      int height = row.getPreferredSize().height;
      assertThat(height).isGreaterThanOrEqualTo(buttonHeight * 2);
      row.setSize(300, height);
      row.doLayout();
      for (java.awt.Component button : row.getComponents()) {
        assertThat(button.getX() + button.getWidth()).isLessThanOrEqualTo(300);
        assertThat(button.getY() + button.getHeight()).isLessThanOrEqualTo(height);
      }
    });
  }

  @Test
  void tableHeadersStayLeftAlignedAfterAThemeChange() throws Exception {
    javax.swing.SwingUtilities.invokeAndWait(() -> {
      javax.swing.JTable table = new javax.swing.JTable(1, 2);
      UiComponents.leftAlignedHeader(table);
      javax.swing.SwingUtilities.updateComponentTreeUI(table.getTableHeader());
      java.awt.Component title =
          table
              .getTableHeader()
              .getDefaultRenderer()
              .getTableCellRendererComponent(table, "Compétence", false, false, -1, 0);
      assertThat(((JLabel) title).getHorizontalAlignment())
          .isEqualTo(javax.swing.SwingConstants.LEADING);
    });
  }

  @Test
  void wrappedTextKeepsTheFontChosenByTheCallerAfterAThemeChange() throws Exception {
    javax.swing.SwingUtilities.invokeAndWait(() -> {
      javax.swing.JTextArea note = UiComponents.mutedText("Les données restent ici.", 18);
      note.setFont(DesignTokens.captionFont());
      javax.swing.JTextArea body = UiComponents.wrappingText("Texte", 18);
      note.updateUI();
      body.updateUI();
      assertThat(note.getFont()).isEqualTo(DesignTokens.captionFont());
      assertThat(body.getFont()).isEqualTo(DesignTokens.bodyFont());
    });
  }

  @Test
  void emptyListShowsItsEmptyTextAndHidesItOnceFilled() throws Exception {
    javax.swing.SwingUtilities.invokeAndWait(() -> {
      javax.swing.DefaultListModel<String> model = new javax.swing.DefaultListModel<>();
      javax.swing.JList<String> list = UiComponents.listWithEmptyText(model, "Aucune démarche");
      list.setSize(300, 80);
      assertThat(inkPixels(list)).isGreaterThan(0);
      model.addElement("");
      list.clearSelection();
      assertThat(inkPixels(list)).isZero();
      assertThat(list.getAccessibleContext().getAccessibleDescription())
          .isEqualTo("Aucune démarche");
    });
  }

  /** Pixels of the muted text color painted in the top band of the list. */
  private static int inkPixels(javax.swing.JList<String> list) {
    java.awt.image.BufferedImage image =
        new java.awt.image.BufferedImage(300, 80, java.awt.image.BufferedImage.TYPE_INT_RGB);
    java.awt.Graphics2D g = image.createGraphics();
    list.paint(g);
    g.dispose();
    int background = list.getBackground().getRGB() & 0xFFFFFF;
    int count = 0;
    for (int x = 0; x < 300; x++) {
      for (int y = 0; y < 24; y++) {
        if ((image.getRGB(x, y) & 0xFFFFFF) != background) count++;
      }
    }
    return count;
  }
}
