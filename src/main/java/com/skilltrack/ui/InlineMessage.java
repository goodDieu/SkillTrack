package com.skilltrack.ui;

import com.skilltrack.util.ValidationException;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.ItemListener;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Function;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.ChangeListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.ListSelectionListener;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.JTextComponent;
import javax.swing.text.View;

/**
 * Inline status line shared by every screen and dialog, so that messages behave the same
 * everywhere:
 *
 * <ul>
 *   <li>a new message always replaces the previous one, and showing a message hides the other
 *       messages of its {@linkplain #exclusive group}, so two contradictory messages never coexist;
 *   <li>an error stays until the next successful action ({@link #clearError()}), until the user
 *       edits a {@linkplain #dismissOn watched} or flagged field, until the selection changes, or
 *       until the screen holding the message is hidden;
 *   <li>a success disappears on its own after {@value #SUCCESS_DELAY_MS} ms, an information after
 *       {@value #INFO_DELAY_MS} ms;
 *   <li>fields passed to {@link #error(String, JComponent...)} get the FlatLaf error outline and
 *       the message as accessible description; both are removed as soon as the message goes away.
 * </ul>
 */
final class InlineMessage extends JLabel {
  enum Kind {
    INFO,
    SUCCESS,
    ERROR
  }

  static final String OUTLINE_PROPERTY = "JComponent.outline";
  static final String OUTLINE_ERROR = "error";
  static final int SUCCESS_DELAY_MS = 4000;
  static final int INFO_DELAY_MS = 6000;
  static final int WRAP_HINT_WIDTH = 320;

  private final Timer clearTimer = new Timer(SUCCESS_DELAY_MS, event -> expire());
  private final Map<JComponent, String> marked = new LinkedHashMap<>();
  private JComponent firstFlagged;
  private final Set<Component> watched = Collections.newSetFromMap(new WeakHashMap<>());
  private List<InlineMessage> group = List.of();
  private Kind kind = Kind.INFO;
  private String plainText = "";
  private boolean wasShowing;

  InlineMessage() {
    setFont(DesignTokens.bodyFont());
    setVisible(false);
    clearTimer.setRepeats(false);
    setBorder(BorderFactory.createEmptyBorder(DesignTokens.SPACE_XS, 0, DesignTokens.SPACE_XS, 0));
    addComponentListener(
        new ComponentAdapter() {
          private int lastWidth = -1;

          @Override
          public void componentResized(ComponentEvent event) {
            if (getWidth() == lastWidth) return;
            lastWidth = getWidth();
            if (!plainText.isEmpty()) revalidate();
          }
        });
    addHierarchyListener(event -> {
      if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0)
        showingChanged(isShowing(), event.getChanged());
    });
  }

  /**
   * Only a hidden ancestor (screen or card switch, closed dialog) dismisses the message; the label
   * hiding or showing itself must not.
   */
  void showingChanged(boolean showing, Component changed) {
    if (wasShowing && !showing && changed != this) clear();
    wasShowing = showing;
  }

  /** Makes the given messages mutually exclusive: showing one clears the others. */
  static void exclusive(InlineMessage... messages) {
    List<InlineMessage> members = List.of(messages);
    for (InlineMessage message : messages) message.group = members;
  }

  void info(String text) {
    show(Kind.INFO, text);
  }

  void success(String text) {
    show(Kind.SUCCESS, text);
  }

  void error(String text) {
    show(Kind.ERROR, text);
  }

  /** Shows an error and flags the fields it concerns until the user corrects one of them. */
  void error(String text, JComponent... fields) {
    show(Kind.ERROR, text);
    for (JComponent field : fields) {
      if (field == null) continue;
      if (firstFlagged == null) firstFlagged = field;
      JComponent target = outlineTarget(field);
      if (!marked.containsKey(target)) {
        marked.put(target, target.getAccessibleContext().getAccessibleDescription());
      }
      target.putClientProperty(OUTLINE_PROPERTY, OUTLINE_ERROR);
      target.getAccessibleContext().setAccessibleDescription(text);
      target.repaint();
      dismissOn(field);
    }
  }

  /** Hides the message, whatever its kind, and removes field outlines. */
  void clear() {
    clearTimer.stop();
    setPreferredSize(null);
    plainText = "";
    setText("");
    setVisible(false);
    unmarkFields();
  }

  /**
   * End of the display delay of a success or an information. The text goes away but, while the
   * screen is displayed, the line keeps its height: content under it must not move by itself under
   * the pointer. The space is released by the next message, edit or screen change.
   */
  void expire() {
    clearTimer.stop();
    int height = getHeight();
    if (!isShowing() || height <= 0) {
      clear();
      return;
    }
    plainText = "";
    setText("");
    getAccessibleContext().setAccessibleName("");
    unmarkFields();
    setPreferredSize(new Dimension(0, height));
  }

  /** Called after a successful action: an error or prompt left from before goes away. */
  void clearError() {
    if (isVisible() && kind != Kind.SUCCESS && !plainText.isEmpty()) clear();
  }

  /**
   * Dismisses an error or information as soon as the user edits or reselects one of the given
   * components (text fields, text areas, combo boxes, spinners, buttons, lists or tables).
   */
  InlineMessage dismissOn(Component... components) {
    for (Component component : components) {
      if (component == null || !watched.add(component)) continue;
      Runnable dismiss = this::clearError;
      if (component instanceof JTextComponent text) {
        text.getDocument().addDocumentListener(documentListener(dismiss));
      } else if (component instanceof JComboBox<?> combo) {
        ActionListener listener = event -> dismiss.run();
        combo.addActionListener(listener);
      } else if (component instanceof JSpinner spinner) {
        ChangeListener listener = event -> dismiss.run();
        spinner.addChangeListener(listener);
      } else if (component instanceof AbstractButton button) {
        ItemListener listener = event -> dismiss.run();
        button.addItemListener(listener);
      } else if (component instanceof JList<?> list) {
        ListSelectionListener listener =
            event -> {
              if (!event.getValueIsAdjusting()) dismiss.run();
            };
        list.addListSelectionListener(listener);
      } else if (component instanceof JTable table) {
        ListSelectionListener listener =
            event -> {
              if (!event.getValueIsAdjusting()) dismiss.run();
            };
        table.getSelectionModel().addListSelectionListener(listener);
      } else if (component instanceof JScrollPane scroll
          && scroll.getViewport().getView() instanceof Component view) {
        watched.remove(component);
        dismissOn(view);
      }
    }
    return this;
  }

  /**
   * Shows {@code form} in an OK / Cancel dialog with an inline message under it. When {@code
   * submit} throws a {@link ValidationException} or an {@link IllegalArgumentException}, the dialog
   * opens again with what the user typed, the error next to the fields and the field it concerns
   * outlined ({@code fieldFor} maps the message to that field, or returns null). Other exceptions
   * propagate to the caller.
   *
   * @return true once {@code submit} succeeded, false when the user cancelled
   */
  static boolean showForm(
      Component parent,
      JComponent form,
      String title,
      Function<String, JComponent> fieldFor,
      Runnable submit) {
    InlineMessage message = new InlineMessage();
    JPanel wrapper = new JPanel(new BorderLayout(0, DesignTokens.SPACE_S));
    wrapper.add(form, BorderLayout.CENTER);
    wrapper.add(reservedLine(message), BorderLayout.SOUTH);
    List<Component> inputs = inputsOf(form);
    message.dismissOn(inputs.toArray(Component[]::new));
    DialogFocus.focusWhenShown(
        wrapper,
        () ->
            message.firstFlagged() != null
                ? message.firstFlagged()
                : inputs.isEmpty() ? null : inputs.get(0));
    while (true) {
      int choice =
          JOptionPane.showConfirmDialog(
              parent, wrapper, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
      if (choice != JOptionPane.OK_OPTION) return false;
      try {
        submit.run();
        return true;
      } catch (ValidationException | IllegalArgumentException exception) {
        // Services throw ValidationException; model records reject blank values with
        // IllegalArgumentException. Both are input mistakes the user can fix in the form.
        JComponent field = fieldFor == null ? null : fieldFor.apply(fieldHint(exception));
        message.error(exception.getMessage(), field);
      }
    }
  }

  /**
   * Holds {@code message} in a slot at least one line high, even while the message is hidden. A
   * dialog that opens again with a one-line error then keeps its size and position: the fields do
   * not move under the pointer.
   */
  static JPanel reservedLine(InlineMessage message) {
    JPanel slot =
        new JPanel(new BorderLayout()) {
          @Override
          public Dimension getPreferredSize() {
            Dimension size = super.getPreferredSize();
            Insets insets = message.getInsets();
            int line = getFontMetrics(message.getFont()).getHeight() + insets.top + insets.bottom;
            return new Dimension(size.width, Math.max(size.height, line));
          }
        };
    slot.setOpaque(false);
    slot.add(message, BorderLayout.CENTER);
    return slot;
  }

  /**
   * What {@link #byKeyword} matches for {@code exception}: the message key of a {@link
   * ValidationException}, which does not depend on the interface language, otherwise the message.
   */
  static String fieldHint(Throwable exception) {
    return exception instanceof ValidationException validation
        ? validation.key()
        : exception.getMessage();
  }

  /**
   * Maps a validation error to a field by keyword: {@code byKeyword("title", title, "date", start)}
   * returns {@code title} for the key {@code validation.title.required}. The first match wins.
   */
  static Function<String, JComponent> byKeyword(Object... keywordsAndFields) {
    return text -> {
      if (text == null) return null;
      String lower = text.toLowerCase(Locale.ROOT);
      for (int index = 0; index + 1 < keywordsAndFields.length; index += 2) {
        if (lower.contains(((String) keywordsAndFields[index]).toLowerCase(Locale.ROOT)))
          return (JComponent) keywordsAndFields[index + 1];
      }
      return null;
    };
  }

  /** Editable inputs of a form, without descending into composite inputs such as spinners. */
  static List<Component> inputsOf(Container root) {
    List<Component> inputs = new ArrayList<>();
    for (Component child : root.getComponents()) {
      if (child instanceof JTextComponent
          || child instanceof JComboBox<?>
          || child instanceof JSpinner
          || child instanceof JToggleButton
          || child instanceof JList<?>
          || child instanceof JTable) {
        inputs.add(child);
      } else if (child instanceof Container container) {
        inputs.addAll(inputsOf(container));
      }
    }
    return inputs;
  }

  /** The message as written, without the markup used to wrap long lines. */
  String text() {
    return plainText;
  }

  /**
   * Long messages wrap onto several lines instead of being cut with an ellipsis. The label never
   * asks for more than {@value #WRAP_HINT_WIDTH} px of width, so that it cannot widen its container
   * (a scrolled form would otherwise get a horizontal scroll bar); it is stretched by its layout
   * and its height follows the width it actually receives.
   */
  @Override
  public Dimension getPreferredSize() {
    Dimension natural = super.getPreferredSize();
    if (isPreferredSizeSet()) return natural;
    int hintWidth = Math.min(natural.width, WRAP_HINT_WIDTH);
    int width = getWidth() > 0 ? getWidth() : Math.max(hintWidth, availableWidth());
    if (natural.width <= width
        || !(getClientProperty(BasicHTML.propertyKey) instanceof View view)) {
      return new Dimension(hintWidth, natural.height);
    }
    Insets insets = getInsets();
    view.setSize(Math.max(1, width - insets.left - insets.right), 0);
    int height = (int) Math.ceil(view.getPreferredSpan(View.Y_AXIS));
    return new Dimension(hintWidth, height + insets.top + insets.bottom);
  }

  @Override
  public Dimension getMaximumSize() {
    return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
  }

  /** Width left in the parent from this label to its right edge, before the first layout. */
  private int availableWidth() {
    Container parent = getParent();
    if (parent == null || parent.getWidth() <= 0) return 0;
    Insets parentInsets = parent.getInsets();
    return parent.getWidth() - Math.max(getX(), parentInsets.left) - parentInsets.right;
  }

  private static String escape(String text) {
    return text.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\n", "<br>");
  }

  Kind kind() {
    return kind;
  }

  boolean isFlagged(JComponent field) {
    return OUTLINE_ERROR.equals(outlineTarget(field).getClientProperty(OUTLINE_PROPERTY));
  }

  int clearDelay() {
    return clearTimer.getInitialDelay();
  }

  boolean autoClearPending() {
    return clearTimer.isRunning();
  }

  private void show(Kind newKind, String text) {
    for (InlineMessage other : group) {
      if (other != this) other.clear();
    }
    unmarkFields();
    setPreferredSize(null);
    kind = newKind;
    plainText = text == null ? "" : text;
    setText(plainText.isBlank() ? "" : "<html>" + escape(plainText) + "</html>");
    applyColor();
    setVisible(text != null && !text.isBlank());
    getAccessibleContext().setAccessibleName(text);
    clearTimer.stop();
    if (newKind != Kind.ERROR) {
      int delay = newKind == Kind.SUCCESS ? SUCCESS_DELAY_MS : INFO_DELAY_MS;
      clearTimer.setInitialDelay(delay);
      clearTimer.setDelay(delay);
      clearTimer.restart();
    }
    revalidateParent();
  }

  private void unmarkFields() {
    firstFlagged = null;
    if (marked.isEmpty()) return;
    for (Map.Entry<JComponent, String> entry : new ArrayList<>(marked.entrySet())) {
      JComponent target = entry.getKey();
      target.putClientProperty(OUTLINE_PROPERTY, null);
      target.getAccessibleContext().setAccessibleDescription(entry.getValue());
      target.repaint();
    }
    marked.clear();
  }

  /** The first field outlined by the current error, or null. */
  JComponent firstFlagged() {
    return marked.isEmpty() ? null : firstFlagged;
  }

  private void revalidateParent() {
    if (getParent() instanceof JComponent parent) {
      parent.revalidate();
      parent.repaint();
      // The wrapped height depends on the label position, known after the first layout pass.
      SwingUtilities.invokeLater(() -> {
        revalidate();
        repaint();
      });
    }
  }

  /** FlatLaf draws the outline of a text area on its scroll pane, not on the area itself. */
  private static JComponent outlineTarget(JComponent field) {
    if (field.getParent() instanceof JViewport
        && SwingUtilities.getAncestorOfClass(JScrollPane.class, field) instanceof JScrollPane s) {
      return s;
    }
    return field;
  }

  private static DocumentListener documentListener(Runnable action) {
    return new DocumentListener() {
      @Override
      public void insertUpdate(DocumentEvent event) {
        action.run();
      }

      @Override
      public void removeUpdate(DocumentEvent event) {
        action.run();
      }

      @Override
      public void changedUpdate(DocumentEvent event) {
        action.run();
      }
    };
  }

  @Override
  public void updateUI() {
    super.updateUI();
    if (kind != null) applyColor();
  }

  private void applyColor() {
    setForeground(
        switch (kind) {
          case INFO -> DesignTokens.muted();
          case SUCCESS -> DesignTokens.success();
          case ERROR -> DesignTokens.danger();
        });
  }
}
