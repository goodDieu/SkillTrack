package com.skilltrack.ui;

import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import com.skilltrack.service.WeeklyJournalAggregator;
import com.skilltrack.util.HtmlSanitizer;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.TransferHandler;

/** Draggable challenge card: title, short description, category, time spent and quick moves. */
final class KanbanCard extends UiComponents.Card {
  private static final int DESCRIPTION_LIMIT = 96;

  private Point pressOrigin;
  private boolean dragStarted;

  KanbanCard(Defi defi, boolean focused, int totalMinutes, KanbanActions actions) {
    super(new BorderLayout(0, DesignTokens.SPACE_S + 4), DesignTokens.SPACE_M - 2);
    setSelected(focused);
    setMaximumSize(new Dimension(Integer.MAX_VALUE, 200));
    setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    setTransferHandler(new DefiTransferHandler(defi.id()));
    getAccessibleContext().setAccessibleName(defi.titre());

    // Title row: title on the left, focus pin and menu on the right
    JPanel titleRow = new JPanel(new BorderLayout(DesignTokens.SPACE_S, 0));
    titleRow.setOpaque(false);
    JLabel title =
        new JLabel(
            "<html><body style='width:190px'>"
                + HtmlSanitizer.escape(defi.titre())
                + "</body></html>");
    title.setFont(DesignTokens.bodyStrongFont());
    title.setForeground(DesignTokens.text());
    titleRow.add(title, BorderLayout.CENTER);

    JPanel tools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
    tools.setOpaque(false);
    if (defi.statut() != DefiStatut.RÉSOLU) {
      JButton pin =
          UiComponents.iconButton(
              focused ? AppIcon.Name.PIN_FILLED : AppIcon.Name.PIN,
              Messages.get(
                  focused ? "kanban.focus.remove.tooltip" : "kanban.focus.toggle.tooltip"));
      pin.setIcon(
          new AppIcon(
              focused ? AppIcon.Name.PIN_FILLED : AppIcon.Name.PIN,
              focused ? DesignTokens.accent() : DesignTokens.muted(),
              DesignTokens.ICON_SIZE));
      pin.addActionListener(event -> actions.toggleFocus(defi));
      tools.add(pin);
    }
    JButton menu = UiComponents.iconButton(AppIcon.Name.MORE, Messages.get("kanban.card.menu"));
    menu.setIcon(new AppIcon(AppIcon.Name.MORE, DesignTokens.muted(), DesignTokens.ICON_SIZE));
    menu.addActionListener(event -> actions.showMenu(defi, menu));
    tools.add(menu);
    JPanel toolsWrapper = new JPanel(new BorderLayout());
    toolsWrapper.setOpaque(false);
    toolsWrapper.add(tools, BorderLayout.NORTH);
    titleRow.add(toolsWrapper, BorderLayout.EAST);

    JPanel body = new JPanel();
    body.setOpaque(false);
    body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
    titleRow.setAlignmentX(LEFT_ALIGNMENT);
    body.add(titleRow);
    if (defi.description() != null && !defi.description().isBlank()) {
      String text = defi.description().trim().replaceAll("\\s+", " ");
      if (text.length() > DESCRIPTION_LIMIT) {
        text = text.substring(0, DESCRIPTION_LIMIT - 3).strip() + "...";
      }
      JLabel description =
          UiComponents.caption(
              "<html><body style='width:190px'>" + HtmlSanitizer.escape(text) + "</body></html>");
      description.setAlignmentX(LEFT_ALIGNMENT);
      body.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
      body.add(description);
    }

    // Footer: category, difficulty, time spent, quick moves
    JPanel footer = new JPanel(new BorderLayout(DesignTokens.SPACE_S, 0));
    footer.setOpaque(false);
    JPanel meta = new JPanel(new FlowLayout(FlowLayout.LEFT, DesignTokens.SPACE_S, 0));
    meta.setOpaque(false);
    if (defi.categorie() != null && !defi.categorie().isBlank()) {
      meta.add(UiComponents.neutralBadge(defi.categorie()));
    }
    meta.add(UiComponents.caption(Messages.format("kanban.card.difficulty", defi.difficulte())));
    if (totalMinutes > 0) {
      JLabel time = UiComponents.caption(WeeklyJournalAggregator.formatMinutes(totalMinutes));
      time.setIcon(new AppIcon(AppIcon.Name.CLOCK, DesignTokens.muted(), 12));
      time.setIconTextGap(DesignTokens.SPACE_XS);
      meta.add(time);
    }

    JPanel moves = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
    moves.setOpaque(false);
    DefiStatut previous = previousStatus(defi.statut());
    DefiStatut next = nextStatus(defi.statut());
    if (previous != null) {
      JButton left =
          UiComponents.iconButton(AppIcon.Name.CHEVRON_LEFT, Messages.get("kanban.card.move.left"));
      left.addActionListener(event -> actions.move(defi, previous));
      moves.add(left);
    }
    if (next != null) {
      JButton right =
          UiComponents.iconButton(
              AppIcon.Name.CHEVRON_RIGHT, Messages.get("kanban.card.move.right"));
      right.addActionListener(event -> actions.move(defi, next));
      moves.add(right);
    }
    footer.add(meta, BorderLayout.CENTER);
    footer.add(moves, BorderLayout.EAST);

    add(body, BorderLayout.CENTER);
    add(footer, BorderLayout.SOUTH);

    MouseAdapter clickAndDragInit =
        new MouseAdapter() {
          @Override
          public void mousePressed(MouseEvent event) {
            pressOrigin = event.getPoint();
            dragStarted = false;
          }

          @Override
          public void mouseClicked(MouseEvent event) {
            if (event.getClickCount() == 2) actions.showDetails(defi);
          }
        };
    MouseMotionAdapter dragStarter =
        new MouseMotionAdapter() {
          @Override
          public void mouseDragged(MouseEvent event) {
            if (pressOrigin == null || dragStarted) return;
            if (pressOrigin.distance(event.getPoint()) >= 6.0) {
              dragStarted = true;
              TransferHandler handler = getTransferHandler();
              if (handler != null) {
                handler.exportAsDrag(KanbanCard.this, event, TransferHandler.MOVE);
              }
            }
          }
        };
    addMouseListener(clickAndDragInit);
    addMouseMotionListener(dragStarter);
    for (Component child : new Component[] {body, title, footer, meta}) {
      child.addMouseListener(clickAndDragInit);
      child.addMouseMotionListener(dragStarter);
    }
  }

  static DefiStatut previousStatus(DefiStatut status) {
    return switch (status) {
      case EN_COURS -> DefiStatut.OUVERT;
      case RÉSOLU -> DefiStatut.EN_COURS;
      default -> null;
    };
  }

  static DefiStatut nextStatus(DefiStatut status) {
    return switch (status) {
      case OUVERT -> DefiStatut.EN_COURS;
      case EN_COURS -> DefiStatut.RÉSOLU;
      default -> null;
    };
  }
}
