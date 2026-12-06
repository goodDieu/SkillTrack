package com.skilltrack.ui;

import com.skilltrack.controller.AppController;
import com.skilltrack.model.Competence;
import com.skilltrack.model.Jalon;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.model.ObjectifType;
import com.skilltrack.service.ProgressionCalculator;
import com.skilltrack.service.UtilisateurService;
import java.awt.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.function.BooleanSupplier;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

public final class ObjectivesPanel extends JPanel {
  private static final DateTimeFormatter DEADLINE_FORMAT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
  private final UiComponents.InlineMessage statusMessage = new UiComponents.InlineMessage();
  private final AppController controller;
  private final UtilisateurService utilisateurService;
  private final ObjectiveTableModel tableModel = new ObjectiveTableModel();
  private final JTable table = new JTable(tableModel);
  private final TableRowSorter<ObjectiveTableModel> sorter = new TableRowSorter<>(tableModel);
  private final JTextField search = new JTextField(18);
  private final JComboBox<String> statusFilter = new JComboBox<>();
  private SwingWorker<List<ObjectiveRow>, Void> activeRefresh;

  public ObjectivesPanel(AppController controller, UtilisateurService utilisateurService) {
    this.controller = controller;
    this.utilisateurService = utilisateurService;
    setLayout(new BorderLayout(0, DesignTokens.SPACE_L));
    setOpaque(false);

    JPanel header = new JPanel(new BorderLayout(DesignTokens.SPACE_M, DesignTokens.SPACE_M));
    header.setOpaque(false);
    JPanel headings = new JPanel();
    headings.setOpaque(false);
    headings.setLayout(new BoxLayout(headings, BoxLayout.Y_AXIS));
    JLabel title = new JLabel(Messages.get("objective.title"));
    title.setFont(DesignTokens.pageTitleFont());
    JLabel subtitle = new JLabel(Messages.get("objective.subtitle"));
    subtitle.setForeground(DesignTokens.muted());
    headings.add(title);
    headings.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
    headings.add(subtitle);

    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    actions.setOpaque(false);
    JButton refresh = new JButton(Messages.get("common.refresh"));
    UiComponents.withIcon(refresh, AppIcon.Name.REFRESH, Messages.get("common.refresh"));
    refresh.addActionListener(event -> refresh());
    JButton create = new JButton(Messages.get("objective.create"));
    UiComponents.withIcon(create, AppIcon.Name.PLUS, Messages.get("objective.create"));
    UiComponents.primary(create);
    create.addActionListener(event -> editObjective(null));
    actions.add(refresh);
    actions.add(create);
    header.add(headings, BorderLayout.WEST);
    header.add(actions, BorderLayout.EAST);

    JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, DesignTokens.SPACE_S, 0));
    controls.setOpaque(false);
    search.putClientProperty("JTextField.placeholderText", Messages.get("objective.search"));
    search.getAccessibleContext().setAccessibleName(Messages.get("objective.search"));
    statusFilter.addItem(Messages.get("common.all.statuses"));
    for (ObjectifStatut status : ObjectifStatut.values()) statusFilter.addItem(statusLabel(status));
    controls.add(search);
    controls.add(statusFilter);
    JPanel top = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
    top.setOpaque(false);
    top.add(header, BorderLayout.NORTH);
    top.add(controls, BorderLayout.SOUTH);
    JPanel pageTop = new JPanel(new BorderLayout(0, DesignTokens.SPACE_S));
    pageTop.setOpaque(false);
    pageTop.add(top, BorderLayout.NORTH);
    pageTop.add(statusMessage, BorderLayout.SOUTH);
    add(pageTop, BorderLayout.NORTH);

    table.setRowHeight(40);
    table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    table.getTableHeader().setReorderingAllowed(false);
    table.setAutoCreateRowSorter(false);
    table.setRowSorter(sorter);
    configureTableRenderers();
    table.getAccessibleContext().setAccessibleName(Messages.get("objective.list"));
    table.addMouseListener(
        new java.awt.event.MouseAdapter() {
          @Override
          public void mouseClicked(java.awt.event.MouseEvent event) {
            if (event.getClickCount() == 2 && table.getSelectedRow() >= 0) showMilestones();
          }
        });
    JScrollPane scroll = new JScrollPane(table);
    scroll.setBorder(DesignTokens.outline());
    add(scroll, BorderLayout.CENTER);

    JPanel rowActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    rowActions.setOpaque(false);
    JButton milestones = new JButton(Messages.get("objective.milestones"));
    UiComponents.withIcon(milestones, AppIcon.Name.DETAILS, Messages.get("objective.milestones"));
    milestones.addActionListener(event -> showMilestones());
    JButton edit = new JButton(Messages.get("common.edit"));
    UiComponents.withIcon(edit, AppIcon.Name.EDIT, Messages.get("common.edit"));
    edit.addActionListener(event -> editSelected());
    JButton delete = new JButton(Messages.get("common.delete"));
    UiComponents.danger(delete);
    UiComponents.withIcon(delete, AppIcon.Name.DELETE, Messages.get("common.delete"));
    delete.addActionListener(event -> deleteSelected());
    rowActions.add(milestones);
    rowActions.add(edit);
    rowActions.add(delete);
    add(rowActions, BorderLayout.SOUTH);

    search
        .getDocument()
        .addDocumentListener(
            new DocumentListener() {
              public void insertUpdate(DocumentEvent event) {
                applyFilters();
              }

              public void removeUpdate(DocumentEvent event) {
                applyFilters();
              }

              public void changedUpdate(DocumentEvent event) {
                applyFilters();
              }
            });
    statusFilter.addActionListener(event -> applyFilters());
    refresh();
  }

  private void configureTableRenderers() {
    table
        .getColumnModel()
        .getColumn(2)
        .setCellRenderer(
            new DefaultTableCellRenderer() {
              @Override
              protected void setValue(Object value) {
                setText(
                    value instanceof LocalDateTime dateTime
                        ? dateTime.format(DEADLINE_FORMAT)
                        : "");
              }
            });
    table
        .getColumnModel()
        .getColumn(4)
        .setCellRenderer(
            new DefaultTableCellRenderer() {
              @Override
              protected void setValue(Object value) {
                setText(value instanceof Integer priority ? priority + "/5" : "");
              }
            });
    table
        .getColumnModel()
        .getColumn(5)
        .setCellRenderer(
            new DefaultTableCellRenderer() {
              @Override
              protected void setValue(Object value) {
                setText(value instanceof Double pct ? String.format("%.0f %%", pct) : "");
              }
            });
  }

  private void refresh() {
    if (activeRefresh != null && !activeRefresh.isDone()) {
      activeRefresh.cancel(true);
    }
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    SwingWorker<List<ObjectiveRow>, Void> worker =
        new SwingWorker<>() {
          @Override
          protected List<ObjectiveRow> doInBackground() {
            long userId =
                utilisateurService
                    .findActive()
                    .orElseThrow(
                        () -> new IllegalStateException(Messages.get("common.profile.missing")))
                    .id();
            List<ObjectiveRow> rows = new ArrayList<>();
            for (Objectif objectif : controller.objectifService().findAll(userId)) {
              List<Jalon> milestones =
                  controller.objectifService().findMilestones(userId, objectif.id());
              double progress =
                  objectif.statut() == ObjectifStatut.ATTEINT
                      ? 100.0
                      : ProgressionCalculator.milestoneProgress(milestones);
              rows.add(new ObjectiveRow(objectif, progress, milestones.size()));
            }
            return rows;
          }

          @Override
          protected void done() {
            if (isCancelled() || activeRefresh != this) return;
            setCursor(Cursor.getDefaultCursor());
            try {
              tableModel.setValues(get());
              applyFilters();
            } catch (Exception exception) {
              showError(Messages.get("objective.error.load"), rootCause(exception));
            }
          }
        };
    activeRefresh = worker;
    worker.execute();
  }

  private void applyFilters() {
    List<RowFilter<Object, Object>> filters = new ArrayList<>();
    String query = search.getText().trim();
    if (!query.isEmpty())
      filters.add(RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(query), 0));
    if (statusFilter.getSelectedIndex() > 0) {
      String status = statusLabel(ObjectifStatut.values()[statusFilter.getSelectedIndex() - 1]);
      filters.add(RowFilter.regexFilter("^" + java.util.regex.Pattern.quote(status) + "$", 3));
    }
    sorter.setRowFilter(filters.isEmpty() ? null : RowFilter.andFilter(filters));
  }

  private static String statusLabel(ObjectifStatut status) {
    String key =
        switch (status) {
          case PLANIFIÉ -> "planned";
          case EN_COURS -> "inprogress";
          case ATTEINT -> "reached";
          case ABANDONNÉ -> "abandoned";
        };
    return Messages.get("objective.status." + key);
  }

  private static String typeLabel(ObjectifType type) {
    String key =
        switch (type) {
          case COURT_TERME -> "short";
          case MOYEN_TERME -> "medium";
          case LONG_TERME -> "long";
        };
    return Messages.get("objective.type." + key);
  }

  private void editSelected() {
    Objectif selected = selectedObjective();
    if (selected != null) editObjective(selected);
  }

  private void editObjective(Objectif existing) {
    JTextField title = new JTextField(existing == null ? "" : existing.titre(), 28);
    JTextArea description = new JTextArea(existing == null ? "" : existing.description(), 4, 28);
    description.setLineWrap(true);
    description.setWrapStyleWord(true);
    JComboBox<ObjectifType> type = new JComboBox<>(ObjectifType.values());
    type.setRenderer((list, value, index, selected, focused) -> {
      JLabel label = new JLabel(value == null ? "" : typeLabel(value));
      if (selected) {
        label.setOpaque(true);
        label.setBackground(list.getSelectionBackground());
        label.setForeground(list.getSelectionForeground());
      }
      return label;
    });
    type.setSelectedItem(existing == null ? ObjectifType.MOYEN_TERME : existing.type());
    JTextField start =
        new JTextField(
            existing == null ? LocalDate.now().toString() : existing.dateDebut().toString(), 12);
    LocalDateTime targetDefault =
        existing == null ? LocalDate.now().plusMonths(1).atTime(9, 0) : existing.dateCible();
    JSpinner targetDate = dateSpinner(targetDefault.toLocalDate());
    JSpinner targetTime = timeSpinner(targetDefault.toLocalTime());
    JComboBox<Integer> priority = new JComboBox<>(new Integer[] {1, 2, 3, 4, 5});
    priority.setSelectedItem(existing == null ? 3 : existing.priorite());
    JComboBox<ObjectifStatut> status = new JComboBox<>(ObjectifStatut.values());
    status.setRenderer((list, value, index, selected, focused) -> {
      JLabel label = new JLabel(value == null ? "" : statusLabel(value));
      if (selected) {
        label.setOpaque(true);
        label.setBackground(list.getSelectionBackground());
        label.setForeground(list.getSelectionForeground());
      }
      return label;
    });
    status.setSelectedItem(existing == null ? ObjectifStatut.PLANIFIÉ : existing.statut());
    JTextField reason = new JTextField(existing == null ? "" : existing.motifAbandon(), 28);
    List<Competence> availableCompetences = controller.competenceService().findAll();
    DefaultListModel<Competence> competenceModel = new DefaultListModel<>();
    availableCompetences.forEach(competenceModel::addElement);
    JList<Competence> competences = new JList<>(competenceModel);
    competences.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
    competences.setVisibleRowCount(Math.min(4, Math.max(2, availableCompetences.size())));
    competences.setCellRenderer((list, competence, index, selectedValue, focused) -> {
      JLabel label =
          new JLabel(
              Messages.format(
                  "objective.form.skill.levels",
                  competence.nom(),
                  competence.niveauActuel(),
                  competence.niveauCible()));
      if (selectedValue) {
        label.setOpaque(true);
        label.setBackground(list.getSelectionBackground());
        label.setForeground(list.getSelectionForeground());
      }
      return label;
    });
    if (existing != null) {
      List<Long> selectedIds =
          controller.objectifService().findCompetenceIds(existing.userId(), existing.id());
      for (int index = 0; index < competenceModel.size(); index++) {
        if (selectedIds.contains(competenceModel.get(index).id()))
          competences.addSelectionInterval(index, index);
      }
    }
    JPanel form = new JPanel(new GridBagLayout());
    addFormRow(form, 0, Messages.get("objective.form.title"), title);
    addFormRow(form, 1, Messages.get("objective.column.type"), type);
    addFormRow(form, 2, Messages.get("objective.form.start"), start);
    JPanel targetFields = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    targetFields.setOpaque(false);
    targetFields.add(targetDate);
    targetFields.add(targetTime);
    addFormRow(form, 3, Messages.get("objective.form.deadline"), targetFields);
    addFormRow(form, 4, Messages.get("objective.column.priority"), priority);
    addFormRow(form, 5, Messages.get("objective.column.status"), status);
    addFormRow(form, 6, Messages.get("objective.form.abandon.reason"), reason);
    addFormRow(form, 7, Messages.get("objective.form.skills"), new JScrollPane(competences));
    addFormRow(
        form,
        8,
        Messages.get("objective.form.description"),
        UiComponents.wrappingScrollPane(description));
    int choice =
        JOptionPane.showConfirmDialog(
            this,
            form,
            Messages.get(existing == null ? "objective.form.create" : "objective.form.edit"),
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE);
    if (choice != JOptionPane.OK_OPTION) return;
    try {
      LocalDate startDate = LocalDate.parse(start.getText().trim());
      LocalDate targetDateLocal = dateValue(targetDate);
      LocalTime targetHour = timeValue(targetTime);
      LocalDateTime targetDateTime = targetDateLocal.atTime(targetHour);
      Objectif value =
          new Objectif(
              existing == null ? 0 : existing.id(),
              existing == null
                  ? utilisateurService
                      .findActive()
                      .orElseThrow(
                          () -> new IllegalStateException(Messages.get("common.profile.missing")))
                      .id()
                  : existing.userId(),
              title.getText().trim(),
              description.getText().trim(),
              (ObjectifType) type.getSelectedItem(),
              startDate,
              targetDateTime,
              (ObjectifStatut) status.getSelectedItem(),
              (Integer) priority.getSelectedItem(),
              reason.getText().trim(),
              existing == null ? java.time.LocalDateTime.now() : existing.dateCreation(),
              java.time.LocalDateTime.now());
      Objectif saved =
          existing == null
              ? controller.objectifService().create(value)
              : controller.objectifService().update(value);
      controller
          .objectifService()
          .setCompetences(
              saved.userId(),
              saved.id(),
              competences.getSelectedValuesList().stream().map(Competence::id).toList());
      refresh();
    } catch (RuntimeException exception) {
      showError(Messages.get("objective.error.save"), exception);
    }
  }

  private JSpinner dateSpinner(LocalDate value) {
    JSpinner spinner =
        new JSpinner(
            new SpinnerDateModel(
                Date.from(value.atStartOfDay(ZoneId.systemDefault()).toInstant()),
                null,
                null,
                Calendar.DAY_OF_MONTH));
    JSpinner.DateEditor editor = new JSpinner.DateEditor(spinner, "dd/MM/yyyy");
    spinner.setEditor(editor);
    spinner.setName("date");
    return spinner;
  }

  private JSpinner timeSpinner(LocalTime value) {
    JSpinner spinner =
        new JSpinner(
            new SpinnerDateModel(
                Date.from(
                    value
                        .atDate(java.time.LocalDate.of(1970, 1, 1))
                        .atZone(ZoneId.systemDefault())
                        .toInstant()),
                null,
                null,
                Calendar.MINUTE));
    JSpinner.DateEditor editor = new JSpinner.DateEditor(spinner, "HH:mm");
    spinner.setEditor(editor);
    spinner.setName("heure");
    return spinner;
  }

  private LocalDate dateValue(JSpinner spinner) {
    Date date = (Date) spinner.getValue();
    return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
  }

  private LocalTime timeValue(JSpinner spinner) {
    Date date = (Date) spinner.getValue();
    return date.toInstant().atZone(ZoneId.systemDefault()).toLocalTime().withSecond(0).withNano(0);
  }

  private void showMilestones() {
    Objectif selected = selectedObjective();
    if (selected == null) return;
    JDialog dialog =
        new JDialog(
            SwingUtilities.getWindowAncestor(this),
            Messages.format("objective.milestones.title", selected.titre()),
            Dialog.ModalityType.APPLICATION_MODAL);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    DefaultListModel<Jalon> model = new DefaultListModel<>();
    JList<Jalon> list = new JList<>(model);
    list.setCellRenderer((items, milestone, index, selectedValue, focused) -> {
      JCheckBox check = new JCheckBox(milestone.libelle(), milestone.fait());
      check.setOpaque(true);
      check.setBackground(selectedValue ? items.getSelectionBackground() : items.getBackground());
      check.setForeground(selectedValue ? items.getSelectionForeground() : items.getForeground());
      check.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
      return check;
    });
    BooleanSupplier reload =
        () -> {
          model.clear();
          try {
            controller
                .objectifService()
                .findMilestones(selected.userId(), selected.id())
                .forEach(model::addElement);
            return true;
          } catch (RuntimeException exception) {
            dialog.dispose();
            showError(Messages.get("objective.error.load.milestones"), exception);
            return false;
          }
        };
    if (!reload.getAsBoolean()) return;
    JLabel progress = new JLabel();
    Runnable updateProgress =
        () -> {
          List<Jalon> current = new ArrayList<>(model.size());
          for (int i = 0; i < model.size(); i++) current.add(model.get(i));
          double pct =
              selected.statut() == ObjectifStatut.ATTEINT
                  ? 100.0
                  : ProgressionCalculator.milestoneProgress(current);
          progress.setText(
              Messages.format(
                  model.size() == 1
                      ? "objective.milestones.progress.one"
                      : "objective.milestones.progress.many",
                  Math.round(pct),
                  model.size()));
        };
    updateProgress.run();
    JPanel content = new JPanel(new BorderLayout(8, 12));
    content.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
    content.add(progress, BorderLayout.NORTH);
    content.add(new JScrollPane(list), BorderLayout.CENTER);
    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
    JButton toggle = new JButton(Messages.get("objective.milestones.toggle"));
    UiComponents.withIcon(
        toggle, AppIcon.Name.CHECK, Messages.get("objective.milestones.toggle.tooltip"));
    toggle.addActionListener(event -> {
      Jalon milestone = list.getSelectedValue();
      if (milestone == null) {
        JOptionPane.showMessageDialog(
            dialog,
            Messages.get("objective.milestones.select"),
            Messages.get("objective.milestones.none.selected"),
            JOptionPane.INFORMATION_MESSAGE);
        return;
      }
      try {
        controller
            .objectifService()
            .setMilestoneDone(selected.userId(), milestone.id(), !milestone.fait());
        if (reload.getAsBoolean()) updateProgress.run();
      } catch (RuntimeException exception) {
        showError(Messages.get("objective.error.toggle.milestone"), exception);
      }
    });
    JButton add = new JButton(Messages.get("objective.milestones.add"));
    UiComponents.withIcon(add, AppIcon.Name.PLUS, Messages.get("objective.milestones.add.tooltip"));
    add.addActionListener(event -> {
      String label = JOptionPane.showInputDialog(dialog, Messages.get("objective.milestones.name"));
      if (label == null) return;
      try {
        controller.objectifService().addMilestone(selected.userId(), selected.id(), label);
        if (reload.getAsBoolean()) updateProgress.run();
      } catch (RuntimeException exception) {
        showError(Messages.get("objective.error.add.milestone"), exception);
      }
    });
    JButton deleteMilestone = new JButton(Messages.get("objective.milestones.delete"));
    UiComponents.danger(deleteMilestone);
    UiComponents.withIcon(
        deleteMilestone, AppIcon.Name.DELETE, Messages.get("objective.milestones.delete"));
    deleteMilestone.addActionListener(event -> {
      Jalon milestone = list.getSelectedValue();
      if (milestone == null) {
        JOptionPane.showMessageDialog(
            dialog,
            Messages.get("objective.milestones.select"),
            Messages.get("objective.milestones.none.selected"),
            JOptionPane.INFORMATION_MESSAGE);
        return;
      }
      if (JOptionPane.showConfirmDialog(
              dialog,
              Messages.format("objective.milestones.delete.confirm", milestone.libelle()),
              Messages.get("objective.milestones.delete"),
              JOptionPane.YES_NO_OPTION,
              JOptionPane.WARNING_MESSAGE)
          != JOptionPane.YES_OPTION) return;
      try {
        if (controller.objectifService().deleteMilestone(selected.userId(), milestone.id())) {
          if (reload.getAsBoolean()) updateProgress.run();
        } else {
          JOptionPane.showMessageDialog(
              dialog,
              Messages.get("objective.milestones.delete.program"),
              Messages.get("objective.milestones.delete"),
              JOptionPane.INFORMATION_MESSAGE);
        }
      } catch (RuntimeException exception) {
        showError(Messages.get("objective.error.delete.milestone"), exception);
      }
    });
    JButton close = new JButton(Messages.get("common.close"));
    UiComponents.withIcon(close, AppIcon.Name.CLOSE, Messages.get("common.close.window"));
    close.addActionListener(event -> dialog.dispose());
    actions.add(toggle);
    actions.add(add);
    actions.add(deleteMilestone);
    actions.add(close);
    content.add(actions, BorderLayout.SOUTH);
    dialog.setContentPane(content);
    dialog.setSize(520, 440);
    dialog.setLocationRelativeTo(this);
    dialog.setVisible(true);
    refresh();
  }

  private void deleteSelected() {
    Objectif selected = selectedObjective();
    if (selected == null) return;
    if (JOptionPane.showConfirmDialog(
            this,
            Messages.format("objective.delete.confirm", selected.titre()),
            Messages.get("objective.delete.title"),
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE)
        != JOptionPane.YES_OPTION) return;
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        if (!controller.objectifService().delete(selected.userId(), selected.id()))
          throw new IllegalStateException(Messages.get("objective.error.missing"));
        return null;
      }

      @Override
      protected void done() {
        setCursor(Cursor.getDefaultCursor());
        try {
          get();
          refresh();
        } catch (Exception exception) {
          showError(Messages.get("objective.error.delete"), rootCause(exception));
        }
      }
    }.execute();
  }

  private Objectif selectedObjective() {
    int row = table.getSelectedRow();
    if (row < 0) {
      statusMessage.info(Messages.get("objective.selection.prompt"));
      return null;
    }
    return tableModel.valueAt(table.convertRowIndexToModel(row)).objectif();
  }

  private void addFormRow(JPanel form, int row, String label, Component field) {
    GridBagConstraints labelConstraints = new GridBagConstraints();
    labelConstraints.gridx = 0;
    labelConstraints.gridy = row;
    labelConstraints.anchor = GridBagConstraints.NORTHWEST;
    labelConstraints.insets = new Insets(5, 0, 8, 12);
    form.add(new JLabel(label), labelConstraints);
    GridBagConstraints fieldConstraints = new GridBagConstraints();
    fieldConstraints.gridx = 1;
    fieldConstraints.gridy = row;
    fieldConstraints.weightx = 1;
    fieldConstraints.fill = GridBagConstraints.HORIZONTAL;
    fieldConstraints.insets = new Insets(0, 0, 8, 0);
    form.add(field, fieldConstraints);
  }

  private Throwable rootCause(Throwable exception) {
    Throwable current = exception;
    while (current.getCause() != null) current = current.getCause();
    return current;
  }

  private void showError(String title, Throwable exception) {
    statusMessage.error(Messages.format("common.error.details", title, exception.getMessage()));
  }

  private record ObjectiveRow(Objectif objectif, double progress, int milestoneCount) {}

  private static final class ObjectiveTableModel extends AbstractTableModel {
    private final String[] columns = {
      Messages.get("objective.column.title"),
      Messages.get("objective.column.type"),
      Messages.get("objective.column.deadline"),
      Messages.get("objective.column.status"),
      Messages.get("objective.column.priority"),
      Messages.get("objective.column.progress")
    };
    private List<ObjectiveRow> values = List.of();

    void setValues(List<ObjectiveRow> values) {
      this.values = List.copyOf(values);
      fireTableDataChanged();
    }

    ObjectiveRow valueAt(int row) {
      return values.get(row);
    }

    @Override
    public int getRowCount() {
      return values.size();
    }

    @Override
    public int getColumnCount() {
      return columns.length;
    }

    @Override
    public String getColumnName(int column) {
      return columns[column];
    }

    @Override
    public Class<?> getColumnClass(int columnIndex) {
      return switch (columnIndex) {
        case 2 -> LocalDateTime.class;
        case 4 -> Integer.class;
        case 5 -> Double.class;
        default -> String.class;
      };
    }

    @Override
    public Object getValueAt(int row, int column) {
      ObjectiveRow value = values.get(row);
      return switch (column) {
        case 0 -> value.objectif().titre();
        case 1 -> typeLabel(value.objectif().type());
        case 2 -> value.objectif().dateCible();
        case 3 -> statusLabel(value.objectif().statut());
        case 4 -> value.objectif().priorite();
        default ->
            value.milestoneCount() == 0
                ? (value.objectif().statut() == ObjectifStatut.ATTEINT ? 100.0 : 0.0)
                : value.progress();
      };
    }
  }
}
