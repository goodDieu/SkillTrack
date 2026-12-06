package com.skilltrack.ui;

import com.skilltrack.model.Jalon;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.service.ObjectifService;
import com.skilltrack.service.ProgressionCalculator;
import com.skilltrack.util.ValidationException;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerDateModel;
import javax.swing.WindowConstants;

/**
 * Milestones of one objective: mark, add, rename, correct the completion date and delete. Days of a
 * programme are shown read-only, since they are edited from the programme itself.
 */
final class MilestonesDialog {
  private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

  private final Component owner;
  private final ObjectifService service;
  private final Objectif objective;
  private final boolean programme;
  private final DefaultListModel<Jalon> model = new DefaultListModel<>();
  private final JList<Jalon> list =
      UiComponents.listWithEmptyText(model, Messages.get("objective.milestones.empty"));
  private final JLabel progress = new JLabel();
  private final InlineMessage message = new InlineMessage();
  private final JButton toggle = new JButton(Messages.get("objective.milestones.toggle"));
  private final JButton add = new JButton(Messages.get("objective.milestones.add"));
  private final JButton edit = new JButton(Messages.get("objective.milestones.edit"));
  private final JButton delete = new JButton(Messages.get("objective.milestones.delete"));
  private JDialog dialog;

  private MilestonesDialog(Component owner, ObjectifService service, Objectif objective) {
    this.owner = owner;
    this.service = service;
    this.objective = objective;
    this.programme = service.isProgrammeObjective(objective.userId(), objective.id());
  }

  /** Opens the modal dialog; returns once it is closed. */
  static void show(Component owner, ObjectifService service, Objectif objective) {
    new MilestonesDialog(owner, service, objective).open();
  }

  private void open() {
    dialog =
        new JDialog(
            javax.swing.SwingUtilities.getWindowAncestor(owner),
            Messages.format("objective.milestones.title", objective.titre()),
            Dialog.ModalityType.APPLICATION_MODAL);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    list.getAccessibleContext().setAccessibleName(Messages.get("objective.milestones"));
    list.setCellRenderer((items, milestone, index, selectedValue, focused) -> {
      JCheckBox check = new JCheckBox(rowText(milestone), milestone.fait());
      check.setOpaque(true);
      check.setBackground(selectedValue ? items.getSelectionBackground() : items.getBackground());
      check.setForeground(selectedValue ? items.getSelectionForeground() : items.getForeground());
      check.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
      return check;
    });
    list.addListSelectionListener(event -> updateButtons());
    list.addMouseListener(
        new MouseAdapter() {
          @Override
          public void mouseClicked(MouseEvent event) {
            if (event.getClickCount() == 2 && list.getSelectedValue() != null && !programme)
              editSelected();
          }
        });
    message.dismissOn(list);
    if (!reload(-1)) return;

    JPanel top = new JPanel();
    top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
    progress.setAlignmentX(Component.LEFT_ALIGNMENT);
    top.add(progress);
    if (programme) {
      JComponent note = UiComponents.mutedText(Messages.get("objective.milestones.programme"), 40);
      note.setAlignmentX(Component.LEFT_ALIGNMENT);
      top.add(javax.swing.Box.createVerticalStrut(DesignTokens.SPACE_S));
      top.add(note);
    }
    // The line is reserved: a message does not push the list down.
    JPanel messageLine = InlineMessage.reservedLine(message);
    messageLine.setAlignmentX(Component.LEFT_ALIGNMENT);
    top.add(messageLine);

    JPanel content = new JPanel(new BorderLayout(8, 12));
    content.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
    content.add(top, BorderLayout.NORTH);
    content.add(new JScrollPane(list), BorderLayout.CENTER);
    content.add(buildActions(), BorderLayout.SOUTH);
    dialog.setContentPane(content);
    dialog.pack();
    dialog.setSize(Math.max(dialog.getWidth(), 760), Math.max(dialog.getHeight(), 480));
    dialog.setLocationRelativeTo(owner);
    updateButtons();
    dialog.setVisible(true);
  }

  private JPanel buildActions() {
    UiComponents.withIcon(
        toggle, AppIcon.Name.CHECK, Messages.get("objective.milestones.toggle.tooltip"));
    toggle.addActionListener(event -> toggleSelected());
    UiComponents.withIcon(add, AppIcon.Name.PLUS, Messages.get("objective.milestones.add.tooltip"));
    add.addActionListener(event -> addMilestone());
    UiComponents.withIcon(
        edit, AppIcon.Name.EDIT, Messages.get("objective.milestones.edit.tooltip"));
    edit.addActionListener(event -> editSelected());
    UiComponents.danger(delete);
    UiComponents.withIcon(delete, AppIcon.Name.DELETE, Messages.get("objective.milestones.delete"));
    delete.addActionListener(event -> deleteSelected());
    if (programme) {
      for (JButton button : new JButton[] {add, edit, delete}) {
        button.setToolTipText(Messages.get("objective.milestones.programme.short"));
      }
    }
    JButton close = new JButton(Messages.get("common.close"));
    UiComponents.withIcon(close, AppIcon.Name.CLOSE, Messages.get("common.close.window"));
    close.addActionListener(event -> dialog.dispose());
    JPanel editing = new JPanel(new FlowLayout(FlowLayout.LEFT, DesignTokens.SPACE_S, 0));
    editing.add(toggle);
    editing.add(add);
    editing.add(edit);
    editing.add(delete);
    JPanel closing = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
    closing.add(close);
    JPanel actions = new JPanel(new BorderLayout(DesignTokens.SPACE_M, 0));
    actions.add(editing, BorderLayout.CENTER);
    actions.add(closing, BorderLayout.EAST);
    return actions;
  }

  private void updateButtons() {
    boolean selected = list.getSelectedValue() != null;
    toggle.setEnabled(selected);
    add.setEnabled(!programme);
    edit.setEnabled(selected && !programme);
    delete.setEnabled(selected && !programme);
  }

  private static String rowText(Jalon milestone) {
    return milestone
        .dateFait()
        .filter(date -> milestone.fait())
        .map(date ->
            Messages.format(
                "objective.milestones.row.done", milestone.libelle(), date.format(DAY_FORMAT)))
        .orElse(milestone.libelle());
  }

  /** Reloads the list, keeps the given milestone selected and refreshes the progress line. */
  private boolean reload(long selectId) {
    try {
      List<Jalon> values = service.findMilestones(objective.userId(), objective.id());
      model.clear();
      values.forEach(model::addElement);
      for (int index = 0; index < model.size(); index++) {
        if (model.get(index).id() == selectId) list.setSelectedIndex(index);
      }
      updateProgress();
      return true;
    } catch (RuntimeException exception) {
      if (dialog.isVisible()) {
        message.error(details("objective.error.load.milestones", exception));
        return false;
      }
      dialog.dispose();
      JOptionPane.showMessageDialog(
          owner,
          details("objective.error.load.milestones", exception),
          Messages.get("objective.milestones"),
          JOptionPane.ERROR_MESSAGE);
      return false;
    }
  }

  private void updateProgress() {
    List<Jalon> current = new ArrayList<>(model.size());
    for (int index = 0; index < model.size(); index++) current.add(model.get(index));
    double pct =
        objective.statut() == ObjectifStatut.ATTEINT
            ? 100.0
            : ProgressionCalculator.milestoneProgress(current);
    progress.setText(
        Messages.format(
            model.size() == 1
                ? "objective.milestones.progress.one"
                : "objective.milestones.progress.many",
            Math.round(pct),
            model.size()));
  }

  private void toggleSelected() {
    Jalon milestone = list.getSelectedValue();
    if (milestone == null) return;
    try {
      service.setMilestoneDone(objective.userId(), milestone.id(), !milestone.fait());
      if (reload(milestone.id())) message.clearError();
    } catch (RuntimeException exception) {
      message.error(details("objective.error.toggle.milestone", exception));
    }
  }

  private void addMilestone() {
    Jalon created = askAndSave(null);
    if (created != null && reload(created.id())) {
      message.success(Messages.get("objective.milestones.added"));
    }
  }

  private void editSelected() {
    Jalon milestone = list.getSelectedValue();
    if (milestone == null) return;
    Jalon saved = askAndSave(milestone);
    if (saved != null && reload(saved.id())) {
      message.success(Messages.get("objective.milestones.saved"));
    }
  }

  /**
   * Shows the milestone form until it is cancelled or saved. A validation error is displayed in the
   * form, next to the field concerned, which stays filled in so the user only fixes the mistake.
   */
  private Jalon askAndSave(Jalon existing) {
    JTextField label = new JTextField(existing == null ? "" : existing.libelle(), 32);
    label.getAccessibleContext().setAccessibleName(Messages.get("objective.milestones.name"));
    JSpinner doneDate = null;
    InlineMessage formMessage = new InlineMessage();
    InlineMessage.exclusive(formMessage, message);
    JPanel form = new JPanel(new GridBagLayout());
    addRow(form, 0, Messages.get("objective.milestones.name"), label);
    if (existing != null && existing.fait()) {
      doneDate = dateSpinner(existing.dateFait().orElse(LocalDate.now()));
      doneDate
          .getAccessibleContext()
          .setAccessibleName(Messages.get("objective.milestones.done.date"));
      addRow(form, 1, Messages.get("objective.milestones.done.date"), doneDate);
    }
    GridBagConstraints messageConstraints = new GridBagConstraints();
    messageConstraints.gridx = 0;
    messageConstraints.gridy = 2;
    messageConstraints.gridwidth = 2;
    messageConstraints.anchor = GridBagConstraints.WEST;
    messageConstraints.fill = GridBagConstraints.HORIZONTAL;
    form.add(InlineMessage.reservedLine(formMessage), messageConstraints);
    formMessage.dismissOn(label, doneDate);
    DialogFocus.focusWhenShown(
        form, () -> formMessage.firstFlagged() != null ? formMessage.firstFlagged() : label);
    String title =
        Messages.get(existing == null ? "objective.milestones.add" : "objective.milestones.edit");
    while (true) {
      int choice =
          JOptionPane.showConfirmDialog(
              dialog, form, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
      if (choice != JOptionPane.OK_OPTION) {
        InlineMessage.exclusive(message);
        return null;
      }
      try {
        Jalon saved =
            existing == null
                ? service.addMilestone(objective.userId(), objective.id(), label.getText())
                : service.updateMilestone(
                    objective.userId(),
                    existing.id(),
                    label.getText(),
                    doneDate == null ? null : dateValue(doneDate));
        InlineMessage.exclusive(message);
        return saved;
      } catch (ValidationException exception) {
        JComponent field =
            doneDate != null && exception.getMessage().contains("date") ? doneDate : label;
        formMessage.error(exception.getMessage(), field);
      } catch (RuntimeException exception) {
        InlineMessage.exclusive(message);
        message.error(
            details(
                existing == null
                    ? "objective.error.add.milestone"
                    : "objective.error.edit.milestone",
                exception));
        return null;
      }
    }
  }

  private void deleteSelected() {
    Jalon milestone = list.getSelectedValue();
    if (milestone == null) return;
    if (JOptionPane.showConfirmDialog(
            dialog,
            UiComponents.wrappingText(
                Messages.format("objective.milestones.delete.confirm", milestone.libelle()), 40),
            Messages.get("objective.milestones.delete"),
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE)
        != JOptionPane.YES_OPTION) return;
    try {
      service.deleteMilestone(objective.userId(), milestone.id());
      if (reload(-1)) message.success(Messages.get("objective.milestones.deleted"));
    } catch (RuntimeException exception) {
      message.error(details("objective.error.delete.milestone", exception));
    }
  }

  private static String details(String key, Throwable exception) {
    Throwable cause = exception;
    while (cause.getCause() != null && cause.getCause() != cause) cause = cause.getCause();
    return Messages.format("common.error.details", Messages.get(key), cause.getMessage());
  }

  private static void addRow(JPanel form, int row, String text, JComponent field) {
    GridBagConstraints labelConstraints = new GridBagConstraints();
    labelConstraints.gridx = 0;
    labelConstraints.gridy = row;
    labelConstraints.anchor = GridBagConstraints.WEST;
    labelConstraints.insets = new Insets(0, 0, DesignTokens.SPACE_S, DesignTokens.SPACE_M);
    JLabel label = new JLabel(text);
    label.setLabelFor(field);
    form.add(label, labelConstraints);
    GridBagConstraints fieldConstraints = new GridBagConstraints();
    fieldConstraints.gridx = 1;
    fieldConstraints.gridy = row;
    fieldConstraints.weightx = 1;
    fieldConstraints.fill = GridBagConstraints.HORIZONTAL;
    fieldConstraints.insets = new Insets(0, 0, DesignTokens.SPACE_S, 0);
    form.add(field, fieldConstraints);
  }

  private static JSpinner dateSpinner(LocalDate value) {
    JSpinner spinner =
        new JSpinner(
            new SpinnerDateModel(
                Date.from(value.atStartOfDay(ZoneId.systemDefault()).toInstant()),
                null,
                null,
                Calendar.DAY_OF_MONTH));
    spinner.setEditor(new JSpinner.DateEditor(spinner, "dd/MM/yyyy"));
    return spinner;
  }

  private static LocalDate dateValue(JSpinner spinner) {
    return ((Date) spinner.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
  }
}
