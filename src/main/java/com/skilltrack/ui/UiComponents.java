package com.skilltrack.ui;

import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.AWTEventListener;
import java.awt.event.ComponentEvent;
import java.awt.event.ContainerEvent;
import java.awt.event.ContainerListener;
import java.awt.event.WindowEvent;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTree;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.text.JTextComponent;

public final class UiComponents {
  /**
   * Client property for opaque panels that manage their own background (for example Kanban
   * columns), so that the theme refresh does not flatten them to the card surface.
   */
  public static final String SELF_THEMED = "skilltrack.selfThemed";

  private static final Set<Container> LISTENING_CONTAINERS =
      Collections.newSetFromMap(new WeakHashMap<>());
  private static boolean cursorListenerInstalled;

  private UiComponents() {}

  public static void installInteractiveCursors() {
    if (!cursorListenerInstalled) {
      AWTEventListener listener =
          event -> {
            if (event instanceof WindowEvent windowEvent
                && windowEvent.getID() == WindowEvent.WINDOW_OPENED) {
              installInteractiveCursors(windowEvent.getWindow());
            } else if (event instanceof ContainerEvent containerEvent
                && containerEvent.getID() == ContainerEvent.COMPONENT_ADDED) {
              installInteractiveCursors(containerEvent.getChild());
            } else if (event instanceof ComponentEvent componentEvent
                && componentEvent.getID() == ComponentEvent.COMPONENT_SHOWN
                && componentEvent.getComponent() instanceof Window window) {
              installInteractiveCursors(window);
            }
          };
      Toolkit.getDefaultToolkit()
          .addAWTEventListener(
              listener,
              AWTEvent.WINDOW_EVENT_MASK
                  | AWTEvent.CONTAINER_EVENT_MASK
                  | AWTEvent.COMPONENT_EVENT_MASK);
      cursorListenerInstalled = true;
    }
    for (Window window : Window.getWindows()) installInteractiveCursors(window);
  }

  static void installInteractiveCursors(Component component) {
    if (isInteractive(component) && !component.isCursorSet()) {
      component.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }
    if (!(component instanceof Container container)) return;
    for (Component child : container.getComponents()) installInteractiveCursors(child);
    synchronized (LISTENING_CONTAINERS) {
      if (!LISTENING_CONTAINERS.add(container)) return;
    }
    container.addContainerListener(
        new ContainerListener() {
          @Override
          public void componentAdded(ContainerEvent event) {
            installInteractiveCursors(event.getChild());
          }

          @Override
          public void componentRemoved(ContainerEvent event) {}
        });
  }

  private static boolean isInteractive(Component component) {
    return component instanceof AbstractButton
        || component instanceof JComboBox<?>
        || component instanceof JList<?>
        || component instanceof JTable
        || component instanceof JTree
        || component instanceof JTabbedPane
        || (!(component instanceof JTextComponent)
            && component.getMouseListeners().length > 0
            && (component instanceof JLabel || component instanceof JPanel));
  }

  static <B extends AbstractButton> B withIcon(B button, AppIcon.Name name, String description) {
    button.setIcon(new AppIcon(name, DesignTokens.ICON_SIZE));
    button.setIconTextGap(DesignTokens.SPACE_S);
    if (description != null && !description.isBlank()) button.setToolTipText(description);
    return button;
  }

  /** True for a scroll pane around an editable text area, which must look like a text field. */
  static boolean isTextInputScrollPane(JScrollPane scrollPane) {
    return scrollPane.getViewport() != null
        && scrollPane.getViewport().getView() instanceof javax.swing.text.JTextComponent text
        && text.isEditable();
  }

  static JScrollPane wrappingScrollPane(JTextArea textArea) {
    JScrollPane scrollPane = new JScrollPane(textArea);
    scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    return scrollPane;
  }

  // ---- Typography ----

  /** Multi-line paragraph that wraps on word boundaries; follows theme changes. */
  static JTextArea wrappingText(String text, int columns) {
    JTextArea area =
        new JTextArea(text, 0, columns) {
          @Override
          public void updateUI() {
            super.updateUI();
            neverScrollToCaret(this);
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder());
            setForeground(DesignTokens.text());
            // A font chosen by the caller (title, caption) survives a theme change.
            if (getFont() == null || getFont() instanceof javax.swing.plaf.UIResource) {
              setFont(DesignTokens.bodyFont());
            }
          }
        };
    area.setLineWrap(true);
    area.setWrapStyleWord(true);
    area.setEditable(false);
    area.setFocusable(false);
    neverScrollToCaret(area);
    area.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
    return area;
  }

  /**
   * Muted caption that wraps onto several lines inside the width its layout gives it. It never asks
   * for more than {@value WrappingCaption#HINT_WIDTH} px, so it cannot widen a form or be cut with
   * an ellipsis as a label would.
   */
  static JTextArea wrappingCaption(String text) {
    return new WrappingCaption(text);
  }

  static final class WrappingCaption extends JTextArea {
    static final int HINT_WIDTH = 200;
    private int lastWidth = -1;

    WrappingCaption(String text) {
      super(text);
      setLineWrap(true);
      setWrapStyleWord(true);
      setEditable(false);
      setFocusable(false);
      neverScrollToCaret(this);
      setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
      getAccessibleContext().setAccessibleName(text);
      addComponentListener(
          new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
              if (getWidth() == lastWidth) return;
              lastWidth = getWidth();
              revalidate();
            }
          });
    }

    @Override
    public void updateUI() {
      super.updateUI();
      neverScrollToCaret(this);
      setOpaque(false);
      setBorder(BorderFactory.createEmptyBorder());
      setForeground(DesignTokens.muted());
      setFont(DesignTokens.captionFont());
    }

    @Override
    public java.awt.Dimension getPreferredSize() {
      java.awt.Dimension natural = super.getPreferredSize();
      return new java.awt.Dimension(Math.min(natural.width, HINT_WIDTH), natural.height);
    }

    @Override
    public java.awt.Dimension getMinimumSize() {
      return new java.awt.Dimension(0, getPreferredSize().height);
    }
  }

  /**
   * Read-only text must not move its caret when its text changes: the caret would scroll the
   * enclosing screen to show it, so a screen could open scrolled down.
   */
  static void neverScrollToCaret(JTextArea area) {
    if (area.getCaret() instanceof javax.swing.text.DefaultCaret caret) {
      caret.setUpdatePolicy(javax.swing.text.DefaultCaret.NEVER_UPDATE);
    }
  }

  /** Muted variant of {@link #wrappingText(String, int)}. */
  static JTextArea mutedText(String text, int columns) {
    JTextArea area =
        new JTextArea(text, 0, columns) {
          @Override
          public void updateUI() {
            super.updateUI();
            neverScrollToCaret(this);
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder());
            setForeground(DesignTokens.muted());
            // A font chosen by the caller (title, caption) survives a theme change.
            if (getFont() == null || getFont() instanceof javax.swing.plaf.UIResource) {
              setFont(DesignTokens.bodyFont());
            }
          }
        };
    area.setLineWrap(true);
    area.setWrapStyleWord(true);
    area.setEditable(false);
    area.setFocusable(false);
    neverScrollToCaret(area);
    area.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
    return area;
  }

  /** Page title (one per screen). */
  static JLabel pageTitle(String text) {
    JLabel label = new JLabel(text);
    label.setFont(DesignTokens.pageTitleFont());
    return label;
  }

  /** Section title inside a page or a card. */
  static JLabel sectionTitle(String text) {
    JLabel label = new JLabel(text);
    label.setFont(DesignTokens.sectionTitleFont());
    return label;
  }

  /** Secondary text in the muted color; follows theme changes. */
  static JLabel caption(String text) {
    JLabel label = new MutedLabel(text);
    label.setFont(DesignTokens.captionFont());
    return label;
  }

  /** Body text in the muted color; follows theme changes. */
  static JLabel mutedBody(String text) {
    JLabel label = new MutedLabel(text);
    label.setFont(DesignTokens.bodyFont());
    return label;
  }

  /**
   * Standard page header: title, optional subtitle, actions aligned right. Returns the header
   * panel; the subtitle label is reachable with {@link #headerSubtitle(JPanel)}.
   */
  static JPanel pageHeader(String title, String subtitle, java.awt.Component... actions) {
    JPanel header = new JPanel(new BorderLayout(DesignTokens.SPACE_M, 0));
    header.setOpaque(false);
    JPanel headings = new JPanel();
    headings.setOpaque(false);
    headings.setLayout(new BoxLayout(headings, BoxLayout.Y_AXIS));
    JLabel titleLabel = pageTitle(title);
    titleLabel.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
    headings.add(titleLabel);
    if (subtitle != null && !subtitle.isBlank()) {
      JLabel subtitleLabel = mutedBody(subtitle);
      subtitleLabel.setName("page.subtitle");
      subtitleLabel.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
      headings.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
      headings.add(subtitleLabel);
    }
    header.add(headings, BorderLayout.WEST);
    if (actions != null && actions.length > 0) {
      JPanel actionRow = flowRight(DesignTokens.SPACE_S);
      for (java.awt.Component action : actions) actionRow.add(action);
      JPanel actionWrapper = new JPanel(new BorderLayout());
      actionWrapper.setOpaque(false);
      actionWrapper.add(actionRow, BorderLayout.NORTH);
      header.add(actionWrapper, BorderLayout.EAST);
    }
    return header;
  }

  // ---- Buttons ----

  /** Main action of a screen or dialog: filled with the accent color. */
  static <B extends AbstractButton> B primary(B button) {
    button.putClientProperty("FlatLaf.styleClass", "primary");
    return button;
  }

  /** Borderless secondary action (toolbars, card menus). */
  static <B extends AbstractButton> B quiet(B button) {
    button.putClientProperty("JButton.buttonType", "borderless");
    button.setFocusPainted(false);
    return button;
  }

  /** Destructive action: neutral button with danger-colored text. */
  static <B extends AbstractButton> B danger(B button) {
    button.putClientProperty("FlatLaf.styleClass", "danger");
    return button;
  }

  /**
   * Asks before an action that loses data (deletion, replacement, restore). The action button
   * carries an explicit verb ({@code actionKey}, for example "Supprimer") in the danger style; the
   * default button, focused when the dialog opens and pressed by Enter, is Cancel. Escape or
   * closing the window cancels too.
   *
   * @return true only when the user pressed the action button
   */
  static boolean confirmDestructive(
      Component parent, Object message, String title, String actionKey) {
    javax.swing.JOptionPane pane = destructiveConfirmPane(message, actionKey);
    javax.swing.JDialog dialog = pane.createDialog(parent, title);
    dialog.getRootPane().setDefaultButton(cancelButtonOf(pane));
    dialog.setVisible(true);
    dialog.dispose();
    return pane.getValue() == actionButtonOf(pane);
  }

  /** The option pane shown by {@link #confirmDestructive}: [action] [Cancel], Cancel selected. */
  static javax.swing.JOptionPane destructiveConfirmPane(Object message, String actionKey) {
    JButton action = danger(new JButton(Messages.get(actionKey)));
    JButton cancel = new JButton(Messages.get("option.cancel"));
    javax.swing.JOptionPane pane =
        new javax.swing.JOptionPane(
            message,
            javax.swing.JOptionPane.WARNING_MESSAGE,
            javax.swing.JOptionPane.DEFAULT_OPTION,
            null,
            new Object[] {action, cancel},
            cancel);
    action.addActionListener(event -> pane.setValue(action));
    cancel.addActionListener(event -> pane.setValue(cancel));
    return pane;
  }

  static JButton actionButtonOf(javax.swing.JOptionPane pane) {
    return (JButton) pane.getOptions()[0];
  }

  static JButton cancelButtonOf(javax.swing.JOptionPane pane) {
    return (JButton) pane.getOptions()[1];
  }

  static JButton iconButton(AppIcon.Name icon, String tooltip) {
    JButton button = new JButton(new AppIcon(icon, DesignTokens.ICON_SIZE));
    button.setToolTipText(tooltip);
    button.getAccessibleContext().setAccessibleName(tooltip);
    button.setMargin(new java.awt.Insets(4, 4, 4, 4));
    return quiet(button);
  }

  // ---- Containers ----

  /** Transparent left-aligned row whose first child lines up with the container edge. */
  static JPanel flowLeft(int gap) {
    JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, gap, 0));
    panel.setOpaque(false);
    panel.setBorder(BorderFactory.createEmptyBorder(0, -gap, 0, 0));
    return panel;
  }

  /** Transparent right-aligned row whose last child lines up with the container edge. */
  /**
   * Aligns the column titles of {@code table} on the left, like its cells, and keeps them so after
   * a theme change.
   */
  static void leftAlignedHeader(JTable table) {
    javax.swing.table.JTableHeader header = table.getTableHeader();
    Runnable apply =
        () -> {
          if (header.getDefaultRenderer() instanceof JLabel label) {
            label.setHorizontalAlignment(SwingConstants.LEADING);
          }
        };
    apply.run();
    header.addPropertyChangeListener("UI", event -> apply.run());
    header.addPropertyChangeListener("defaultRenderer", event -> apply.run());
  }

  /**
   * List that shows {@code emptyText} in the muted color, at the top left, while it has no item, so
   * that an empty history reads as empty rather than as a blank box.
   */
  static <T> JList<T> listWithEmptyText(javax.swing.ListModel<T> model, String emptyText) {
    JList<T> list =
        new JList<>(model) {
          @Override
          protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (getModel().getSize() > 0) return;
            Graphics2D g = (Graphics2D) graphics.create();
            try {
              g.setRenderingHint(
                  RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
              g.setFont(DesignTokens.bodyFont());
              g.setColor(DesignTokens.muted());
              java.awt.FontMetrics metrics = g.getFontMetrics();
              // Wrapped on words within the visible width: the text is never cut.
              int maxWidth = Math.max(40, getVisibleRect().width - 2 * DesignTokens.SPACE_S);
              int y = DesignTokens.SPACE_S + metrics.getAscent();
              StringBuilder line = new StringBuilder();
              for (String word : emptyText.split(" ")) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && metrics.stringWidth(candidate) > maxWidth) {
                  g.drawString(line.toString(), DesignTokens.SPACE_S, y);
                  y += metrics.getHeight();
                  line.setLength(0);
                  line.append(word);
                } else {
                  line.setLength(0);
                  line.append(candidate);
                }
              }
              g.drawString(line.toString(), DesignTokens.SPACE_S, y);
            } finally {
              g.dispose();
            }
          }
        };
    list.getAccessibleContext().setAccessibleDescription(emptyText);
    return list;
  }

  /** Left-aligned row of controls that wraps onto new lines when the width runs out. */
  static JPanel wrapLeft(int gap) {
    JPanel panel = new JPanel(new WrapLayout(gap));
    panel.setOpaque(false);
    // FlowLayout starts each line after one gap; the negative inset puts the first control flush.
    panel.setBorder(BorderFactory.createEmptyBorder(0, -gap, 0, 0));
    return panel;
  }

  static JPanel flowRight(int gap) {
    JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, gap, 0));
    panel.setOpaque(false);
    panel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, -gap));
    return panel;
  }

  /** Card with surface background, 1 px neutral outline and uniform padding. */
  static Card card(LayoutManager layout) {
    return new Card(layout, DesignTokens.SPACE_M);
  }

  static Card card(LayoutManager layout, int padding) {
    return new Card(layout, padding);
  }

  static Badge badge(String text, Color foreground) {
    return new Badge(text, foreground);
  }

  /** Neutral badge (muted text on a light neutral fill). */
  static Badge neutralBadge(String text) {
    return new Badge(text, null);
  }

  /** Label in muted color that refreshes itself when the look and feel changes. */
  static final class MutedLabel extends JLabel {
    MutedLabel(String text) {
      super(text);
      setForeground(DesignTokens.muted());
    }

    @Override
    public void updateUI() {
      super.updateUI();
      setForeground(DesignTokens.muted());
    }
  }

  /** Theme-aware card panel. */
  static class Card extends JPanel {
    private int padding;
    private boolean selected;

    Card(LayoutManager layout, int padding) {
      super(layout);
      this.padding = padding;
      applyTheme();
    }

    void setSelected(boolean selected) {
      this.selected = selected;
      applyTheme();
      repaint();
    }

    @Override
    public void updateUI() {
      super.updateUI();
      applyTheme();
    }

    private void applyTheme() {
      setOpaque(true);
      setBackground(DesignTokens.surface());
      setBorder(DesignTokens.card(selected, padding));
    }
  }

  /** Small rounded label used for statuses and categories. */
  static final class Badge extends JLabel {
    private final Color tone;

    Badge(String text, Color tone) {
      super(text);
      this.tone = tone;
      setOpaque(false);
      setBorder(BorderFactory.createEmptyBorder(2, DesignTokens.SPACE_S, 2, DesignTokens.SPACE_S));
      setFont(DesignTokens.captionFont());
      setHorizontalAlignment(SwingConstants.CENTER);
      applyTheme();
    }

    @Override
    public void updateUI() {
      super.updateUI();
      applyTheme();
    }

    private void applyTheme() {
      // tone is null while the superclass constructor runs
      setForeground(tone == null ? DesignTokens.muted() : tone);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics.create();
      try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color fill =
            tone == null
                ? DesignTokens.mix(DesignTokens.surface(), DesignTokens.text(), 0.07)
                : DesignTokens.badgeBackground(tone);
        g.setColor(fill);
        int arc = Math.min(DesignTokens.RADIUS * 2, getHeight());
        g.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
      } finally {
        g.dispose();
      }
      super.paintComponent(graphics);
    }
  }
}
