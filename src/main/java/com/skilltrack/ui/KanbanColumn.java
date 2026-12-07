package com.skilltrack.ui;

import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DropTargetAdapter;
import java.awt.dnd.DropTargetDragEvent;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.dnd.DropTargetEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/** One Kanban column: header with count, scrollable cards, drop target and inline quick add. */
final class KanbanColumn extends JPanel {
  private final DefiStatut status;
  private final KanbanActions actions;
  private final JPanel cardsList = new ColumnListPanel();
  private final UiComponents.Badge countBadge = UiComponents.neutralBadge("0");
  private boolean dragOver;

  KanbanColumn(DefiStatut status, String title, boolean allowQuickAdd, KanbanActions actions) {
    this.status = status;
    this.actions = actions;
    setLayout(new BorderLayout(0, DesignTokens.SPACE_S + 4));
    applyTheme();

    JPanel header = new JPanel(new BorderLayout(DesignTokens.SPACE_S, 0));
    header.setOpaque(false);
    JLabel heading = new JLabel(title);
    heading.setFont(DesignTokens.bodyStrongFont());
    JPanel left = UiComponents.flowLeft(DesignTokens.SPACE_S);
    left.add(heading);
    left.add(countBadge);
    header.add(left, BorderLayout.WEST);
    add(header, BorderLayout.NORTH);

    cardsList.setOpaque(false);
    cardsList.setLayout(new BoxLayout(cardsList, BoxLayout.Y_AXIS));
    JScrollPane cardsScroll = new JScrollPane(cardsList);
    cardsScroll.setBorder(BorderFactory.createEmptyBorder());
    cardsScroll.setOpaque(false);
    cardsScroll.getViewport().setOpaque(false);
    cardsScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    cardsScroll.getVerticalScrollBar().setUnitIncrement(DesignTokens.SPACE_M);
    add(cardsScroll, BorderLayout.CENTER);

    if (allowQuickAdd) add(buildQuickAddBox(), BorderLayout.SOUTH);

    installDropTarget(this);
    installDropTarget(cardsList);
    installDropTarget(cardsScroll.getViewport());
  }

  @Override
  public void updateUI() {
    super.updateUI();
    applyTheme();
  }

  private void applyTheme() {
    putClientProperty(UiComponents.SELF_THEMED, Boolean.TRUE);
    Color background = DesignTokens.mix(DesignTokens.canvas(), DesignTokens.surface(), 0.4);
    setBackground(dragOver ? DesignTokens.accentSubtle() : background);
    setBorder(DesignTokens.card(dragOver, DesignTokens.SPACE_S + 4));
  }

  void setCards(List<Defi> items, Set<Long> focusedIds, Map<Long, Integer> minutesByDefi) {
    countBadge.setText(String.valueOf(items.size()));
    cardsList.removeAll();
    if (items.isEmpty()) {
      JLabel empty =
          UiComponents.caption(
              "<html><body style='width:180px'>"
                  + Messages.get("kanban.column.empty")
                  + "</body></html>");
      empty.setBorder(
          BorderFactory.createEmptyBorder(
              DesignTokens.SPACE_M, DesignTokens.SPACE_XS, DesignTokens.SPACE_M, 0));
      empty.setAlignmentX(LEFT_ALIGNMENT);
      cardsList.add(empty);
    } else {
      for (Defi defi : items) {
        KanbanCard card =
            new KanbanCard(
                defi,
                focusedIds.contains(defi.id()),
                minutesByDefi.getOrDefault(defi.id(), 0),
                actions);
        card.setAlignmentX(LEFT_ALIGNMENT);
        cardsList.add(card);
        cardsList.add(Box.createVerticalStrut(DesignTokens.SPACE_S));
      }
    }
    cardsList.revalidate();
    cardsList.repaint();
  }

  private JPanel buildQuickAddBox() {
    CardLayout layout = new CardLayout();
    JPanel wrapper = new JPanel(layout);
    wrapper.setOpaque(false);

    JButton trigger = new JButton(Messages.get("kanban.quick.add"));
    trigger.setIcon(new AppIcon(AppIcon.Name.PLUS, DesignTokens.ICON_SIZE));
    trigger.setHorizontalAlignment(SwingConstants.LEFT);
    UiComponents.quiet(trigger);
    trigger.setForeground(DesignTokens.muted());

    JTextField input = new JTextField();
    input.putClientProperty("JTextField.placeholderText", Messages.get("kanban.quick.placeholder"));
    input.addActionListener(event -> {
      String text = input.getText().trim();
      input.setText("");
      layout.show(wrapper, "BTN");
      if (!text.isEmpty()) actions.quickCreate(status, text);
    });
    input.addKeyListener(
        new KeyAdapter() {
          @Override
          public void keyPressed(KeyEvent event) {
            if (event.getKeyCode() == KeyEvent.VK_ESCAPE) {
              input.setText("");
              layout.show(wrapper, "BTN");
            }
          }
        });
    trigger.addActionListener(event -> {
      layout.show(wrapper, "INPUT");
      input.requestFocusInWindow();
    });

    wrapper.add(trigger, "BTN");
    wrapper.add(input, "INPUT");
    layout.show(wrapper, "BTN");
    return wrapper;
  }

  private void setDragOver(boolean over) {
    if (dragOver == over) return;
    dragOver = over;
    applyTheme();
    repaint();
  }

  private void installDropTarget(Component target) {
    // Sans ecran (CI, mode headless), DropTarget leve HeadlessException : pas de glisser-deposer.
    if (GraphicsEnvironment.isHeadless()) return;
    new DropTarget(
        target,
        DnDConstants.ACTION_MOVE,
        new DropTargetAdapter() {
          @Override
          public void dragEnter(DropTargetDragEvent event) {
            if (event.isDataFlavorSupported(DefiTransferHandler.DEFI_ID_FLAVOR)) {
              event.acceptDrag(DnDConstants.ACTION_MOVE);
              setDragOver(true);
            } else {
              event.rejectDrag();
            }
          }

          @Override
          public void dragExit(DropTargetEvent event) {
            setDragOver(false);
          }

          @Override
          public void drop(DropTargetDropEvent event) {
            setDragOver(false);
            if (!event.isDataFlavorSupported(DefiTransferHandler.DEFI_ID_FLAVOR)) {
              event.rejectDrop();
              return;
            }
            event.acceptDrop(DnDConstants.ACTION_MOVE);
            try {
              Long defiId =
                  (Long)
                      event.getTransferable().getTransferData(DefiTransferHandler.DEFI_ID_FLAVOR);
              event.dropComplete(true);
              if (defiId != null) {
                SwingUtilities.invokeLater(() -> actions.moveById(defiId, status));
              }
            } catch (Exception exception) {
              event.dropComplete(false);
            }
          }
        },
        true);
  }

  private static final class ColumnListPanel extends JPanel implements Scrollable {
    @Override
    public Dimension getPreferredScrollableViewportSize() {
      return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
      return DesignTokens.SPACE_M;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
      return Math.max(visibleRect.height - DesignTokens.SPACE_M, DesignTokens.SPACE_M);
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
