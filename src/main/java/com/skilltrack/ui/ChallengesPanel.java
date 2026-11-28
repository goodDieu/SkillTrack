package com.skilltrack.ui;

import com.skilltrack.controller.AppController;
import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import com.skilltrack.model.Demarche;
import com.skilltrack.model.DemarcheResultat;
import com.skilltrack.service.UtilisateurService;
import com.skilltrack.util.ValidationException;
import java.awt.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableRowSorter;

public final class ChallengesPanel extends JPanel {
  private static final DateTimeFormatter DATE_FORMAT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
  private final AppController controller;
  private final UtilisateurService utilisateurService;
  private final DefiTableModel tableModel = new DefiTableModel();
  private final JTable table = new JTable(tableModel);
  private final TableRowSorter<DefiTableModel> sorter = new TableRowSorter<>(tableModel);
  private final JTextField search = new JTextField(18);
  private final JComboBox<String> statusFilter = new JComboBox<>();

  public ChallengesPanel(AppController controller, UtilisateurService utilisateurService) {
    this.controller = controller;
    this.utilisateurService = utilisateurService;
    setLayout(new BorderLayout(0, 18));
    setOpaque(false);

    JPanel header = new JPanel(new BorderLayout(12, 12));
    header.setOpaque(false);
    JPanel headings = new JPanel();
    headings.setOpaque(false);
    headings.setLayout(new BoxLayout(headings, BoxLayout.Y_AXIS));
    JLabel title = new JLabel(Messages.get("challenge.title"));
    title.setFont(title.getFont().deriveFont(Font.BOLD, 26f));
    JLabel subtitle = new JLabel(Messages.get("challenge.subtitle"));
    subtitle.setForeground(UIManager.getColor("Label.disabledForeground"));
    headings.add(title);
    headings.add(Box.createVerticalStrut(4));
    headings.add(subtitle);

    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    actions.setOpaque(false);
    JButton refresh = new JButton(Messages.get("common.refresh"));
    UiComponents.withIcon(refresh, AppIcon.Name.REFRESH, Messages.get("common.refresh"));
    refresh.setToolTipText(Messages.get("common.refresh"));
    refresh.addActionListener(event -> refresh());
    JButton create = new JButton(Messages.get("challenge.create"));
    UiComponents.withIcon(create, AppIcon.Name.PLUS, Messages.get("challenge.create"));
    create.setToolTipText(Messages.get("challenge.create"));
    create.putClientProperty("JButton.buttonType", "roundRect");
    create.addActionListener(event -> createChallenge());
    actions.add(refresh);
    actions.add(create);
    header.add(headings, BorderLayout.WEST);
    header.add(actions, BorderLayout.EAST);

    JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
    controls.setOpaque(false);
    search.putClientProperty("JTextField.placeholderText", Messages.get("challenge.search"));
    search.getAccessibleContext().setAccessibleName(Messages.get("challenge.search"));
    statusFilter.addItem(Messages.get("common.all.statuses"));
    for (DefiStatut status : DefiStatut.values()) statusFilter.addItem(statusLabel(status));
    statusFilter.getAccessibleContext().setAccessibleName(Messages.get("challenge.column.status"));
    controls.add(search);
    controls.add(statusFilter);
    JPanel top = new JPanel(new BorderLayout(0, 14));
    top.setOpaque(false);
    top.add(header, BorderLayout.NORTH);
    top.add(controls, BorderLayout.SOUTH);
    add(top, BorderLayout.NORTH);

    table.setRowHeight(48);
    table.setIntercellSpacing(new Dimension(0, 0));
    table.getTableHeader().setReorderingAllowed(false);
    table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    table.setAutoCreateRowSorter(false);
    table.setRowSorter(sorter);
    table.getAccessibleContext().setAccessibleName(Messages.get("challenge.list"));
    table.addMouseListener(
        new java.awt.event.MouseAdapter() {
          @Override
          public void mouseClicked(java.awt.event.MouseEvent event) {
            if (event.getClickCount() == 2 && table.getSelectedRow() >= 0) showDetails();
          }
        });
    table.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "showDetails");
    table
        .getActionMap()
        .put(
            "showDetails",
            new AbstractAction() {
              @Override
              public void actionPerformed(java.awt.event.ActionEvent event) {
                showDetails();
              }
            });
    JScrollPane scroll = new JScrollPane(table);
    scroll.setBorder(BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")));
    add(scroll, BorderLayout.CENTER);

    JPanel rowActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    rowActions.setOpaque(false);
    JButton details = new JButton(Messages.get("challenge.details"));
    UiComponents.withIcon(details, AppIcon.Name.DETAILS, Messages.get("challenge.details"));
    details.addActionListener(event -> showDetails());
    JButton edit = new JButton(Messages.get("common.edit"));
    UiComponents.withIcon(edit, AppIcon.Name.EDIT, Messages.get("common.edit"));
    edit.addActionListener(event -> editChallenge());
    JButton step = new JButton(Messages.get("challenge.step.add"));
    UiComponents.withIcon(step, AppIcon.Name.PLUS, Messages.get("challenge.step.add"));
    step.addActionListener(event -> addStep());
    JButton resolve = new JButton(Messages.get("challenge.resolve"));
    UiComponents.withIcon(resolve, AppIcon.Name.CHECK, Messages.get("challenge.resolve"));
    resolve.addActionListener(event -> resolveChallenge());
    JButton abandon = new JButton(Messages.get("challenge.abandon"));
    UiComponents.withIcon(abandon, AppIcon.Name.CLOSE, Messages.get("challenge.abandon"));
    abandon.addActionListener(event -> abandonChallenge());
    JButton delete = new JButton(Messages.get("common.delete"));
    UiComponents.withIcon(delete, AppIcon.Name.DELETE, Messages.get("common.delete"));
    delete.addActionListener(event -> deleteChallenge());
    rowActions.add(details);
    rowActions.add(edit);
    rowActions.add(step);
    rowActions.add(resolve);
    rowActions.add(abandon);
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

  private void refresh() {
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    SwingWorker<List<Defi>, Void> worker =
        new SwingWorker<>() {
          @Override
          protected List<Defi> doInBackground() {
            return controller.defiService().findAll(activeUserId());
          }

          @Override
          protected void done() {
            setCursor(Cursor.getDefaultCursor());
            try {
              tableModel.setValues(get());
              applyFilters();
            } catch (Exception exception) {
              showError(Messages.get("challenge.error.load"), rootCause(exception));
            }
          }
        };
    worker.execute();
  }

  private void applyFilters() {
    List<RowFilter<Object, Object>> filters = new ArrayList<>();
    String query = search.getText().trim();
    if (!query.isEmpty())
      filters.add(RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(query), 0, 3));
    if (statusFilter.getSelectedIndex() > 0) {
      String status = statusLabel(DefiStatut.values()[statusFilter.getSelectedIndex() - 1]);
      filters.add(RowFilter.regexFilter("^" + java.util.regex.Pattern.quote(status) + "$", 1));
    }
    sorter.setRowFilter(filters.isEmpty() ? null : RowFilter.andFilter(filters));
  }

  private static String statusLabel(DefiStatut status) {
    String key =
        switch (status) {
          case OUVERT -> "open";
          case EN_COURS -> "inprogress";
          case RÉSOLU -> "resolved";
          case ABANDONNÉ -> "abandoned";
        };
    return Messages.get("challenge.status." + key);
  }

  private static String resultLabel(DemarcheResultat result) {
    String key =
        switch (result) {
          case ÉCHEC -> "failure";
          case PARTIEL -> "partial";
          case SUCCÈS -> "success";
        };
    return Messages.get("challenge.result." + key);
  }

  private void createChallenge() {
    showChallengeEditor(null);
  }

  private void editChallenge() {
    Defi selected = selectedChallenge();
    if (selected != null) showChallengeEditor(selected);
  }

  private void showChallengeEditor(Defi existing) {
    JTextField title = new JTextField(existing == null ? "" : existing.titre(), 28);
    JTextField category =
        new JTextField(
            existing == null ? Messages.get("challenge.category.default") : existing.categorie(),
            28);
    JTextArea description = new JTextArea(existing == null ? "" : existing.description(), 5, 28);
    JTextField abandonReason = new JTextField(existing == null ? "" : existing.motifAbandon(), 28);
    description.setLineWrap(true);
    description.setWrapStyleWord(true);
    JComboBox<Integer> difficulty = new JComboBox<>(new Integer[] {1, 2, 3, 4, 5});
    difficulty.setSelectedItem(existing == null ? 1 : existing.difficulte());
    JComboBox<DefiStatut> status = new JComboBox<>(DefiStatut.values());
    status.setRenderer((list, value, index, selected, focused) -> {
      JLabel label = new JLabel(value == null ? "" : statusLabel(value));
      if (selected) {
        label.setOpaque(true);
        label.setBackground(list.getSelectionBackground());
        label.setForeground(list.getSelectionForeground());
      }
      return label;
    });
    status.setSelectedItem(existing == null ? DefiStatut.OUVERT : existing.statut());
    status.setEnabled(existing != null);
    JPanel form = new JPanel(new GridBagLayout());
    int row = 0;
    addFormRow(form, row++, Messages.get("challenge.form.title"), title);
    addFormRow(form, row++, Messages.get("challenge.form.category"), category);
    addFormRow(form, row++, Messages.get("challenge.form.difficulty"), difficulty);
    addFormRow(form, row++, Messages.get("challenge.column.status"), status);
    addFormRow(form, row++, Messages.get("challenge.form.abandon.reason"), abandonReason);
    addFormRow(
        form,
        row,
        Messages.get("challenge.form.description"),
        UiComponents.wrappingScrollPane(description));
    int choice =
        JOptionPane.showConfirmDialog(
            this,
            form,
            Messages.get(existing == null ? "challenge.form.create" : "challenge.form.edit"),
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE);
    if (choice != JOptionPane.OK_OPTION) return;
    try {
      String challengeTitle = title.getText().trim();
      if (challengeTitle.isEmpty())
        throw new ValidationException(Messages.get("challenge.form.title.required"));
      DefiStatut newStatus = (DefiStatut) status.getSelectedItem();
      LocalDateTime now = LocalDateTime.now();
      Defi challenge =
          Defi.builder()
              .id(existing == null ? 0 : existing.id())
              .userId(
                  existing == null
                      ? utilisateurService
                          .findActive()
                          .orElseThrow(
                              () -> new ValidationException(Messages.get("common.profile.missing")))
                          .id()
                      : existing.userId())
              .objectifId(existing == null ? null : existing.objectifId().orElse(null))
              .titre(challengeTitle)
              .description(description.getText().trim())
              .categorie(
                  category.getText().trim().isEmpty()
                      ? Messages.get("challenge.category.default")
                      : category.getText().trim())
              .motifAbandon(abandonReason.getText().trim())
              .statut(newStatus)
              .difficulte((Integer) difficulty.getSelectedItem())
              .dateCreation(existing == null ? now : existing.dateCreation())
              .dateResolution(
                  newStatus == DefiStatut.RÉSOLU
                      ? existing == null ? now : existing.dateResolution().orElse(now)
                      : null)
              .dateMaj(now)
              .build();
      if (existing == null) controller.defiService().create(challenge);
      else controller.defiService().update(challenge);
      refresh();
    } catch (RuntimeException exception) {
      showError(Messages.get("challenge.error.save"), exception);
    }
  }

  private void showDetails() {
    Defi selected = selectedChallenge();
    if (selected == null) return;
    JDialog dialog =
        new JDialog(
            SwingUtilities.getWindowAncestor(this),
            selected.titre(),
            Dialog.ModalityType.APPLICATION_MODAL);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    JPanel content = new JPanel(new BorderLayout(12, 12));
    content.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
    JLabel summary =
        new JLabel(
            "<html><b>"
                + escape(statusLabel(selected.statut()))
                + "</b> &nbsp;·&nbsp; "
                + escape(selected.categorie())
                + " &nbsp;·&nbsp; "
                + escape(Messages.get("challenge.form.difficulty"))
                + " "
                + selected.difficulte()
                + "/5<br><br>"
                + escape(
                        selected.description() == null || selected.description().isBlank()
                            ? Messages.get("challenge.details.no.description")
                            : selected.description())
                    .replace("\n", "<br>")
                + (selected.motifAbandon() == null || selected.motifAbandon().isBlank()
                    ? ""
                    : "<br><br><b>"
                        + escape(Messages.get("challenge.form.abandon.reason"))
                        + ":</b> "
                        + escape(selected.motifAbandon()).replace("\n", "<br>"))
                + "</html>");
    content.add(summary, BorderLayout.NORTH);
    DefaultListModel<Demarche> steps = new DefaultListModel<>();
    JList<Demarche> stepList = new JList<>(steps);
    stepList.setCellRenderer((list, step, index, selectedValue, focused) -> {
      JLabel label =
          new JLabel(
              "<html><b>"
                  + escape(step.description())
                  + "</b><br>"
                  + step.date().format(DATE_FORMAT)
                  + " · "
                  + resultLabel(step.resultat())
                  + (step.tempsPasseMin() == null ? "" : " · " + step.tempsPasseMin() + " min")
                  + (step.notes() == null || step.notes().isBlank()
                      ? ""
                      : "<br>" + escape(step.notes()))
                  + "</html>");
      label.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
      if (selectedValue) {
        label.setOpaque(true);
        label.setBackground(list.getSelectionBackground());
        label.setForeground(list.getSelectionForeground());
      }
      return label;
    });
    try {
      controller
          .demarcheService()
          .findByDefiId(activeUserId(), selected.id())
          .forEach(steps::addElement);
    } catch (RuntimeException exception) {
      dialog.dispose();
      showError(Messages.get("challenge.error.load.steps"), exception);
      return;
    }
    JPanel stepPanel = new JPanel(new BorderLayout(0, 8));
    stepPanel.add(new JLabel(Messages.get("challenge.steps.history")), BorderLayout.NORTH);
    stepPanel.add(new JScrollPane(stepList), BorderLayout.CENTER);
    content.add(stepPanel, BorderLayout.CENTER);
    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
    JButton addStep = new JButton(Messages.get("challenge.steps.add"));
    UiComponents.withIcon(addStep, AppIcon.Name.PLUS, Messages.get("challenge.steps.add"));
    addStep.addActionListener(event -> {
      if (showStepEditor(selected)) {
        steps.clear();
        try {
          controller
              .demarcheService()
              .findByDefiId(activeUserId(), selected.id())
              .forEach(steps::addElement);
        } catch (RuntimeException exception) {
          dialog.dispose();
          showError(Messages.get("challenge.error.refresh.steps"), exception);
        }
      }
    });
    JButton close = new JButton(Messages.get("common.close"));
    UiComponents.withIcon(close, AppIcon.Name.CLOSE, Messages.get("common.close.window"));
    close.addActionListener(event -> dialog.dispose());
    actions.add(addStep);
    actions.add(close);
    content.add(actions, BorderLayout.SOUTH);
    dialog.setContentPane(content);
    dialog.setSize(620, 520);
    dialog.setLocationRelativeTo(this);
    dialog.setVisible(true);
  }

  private void addStep() {
    Defi selected = selectedChallenge();
    if (selected != null && showStepEditor(selected)) refresh();
  }

  private boolean showStepEditor(Defi challenge) {
    JTextField title = new JTextField(28);
    JTextArea notes = new JTextArea(4, 28);
    notes.setLineWrap(true);
    notes.setWrapStyleWord(true);
    JComboBox<DemarcheResultat> result = new JComboBox<>(DemarcheResultat.values());
    result.setRenderer((list, value, index, selected, focused) -> {
      JLabel label = new JLabel(value == null ? "" : resultLabel(value));
      if (selected) {
        label.setOpaque(true);
        label.setBackground(list.getSelectionBackground());
        label.setForeground(list.getSelectionForeground());
      }
      return label;
    });
    JSpinner minutes = new JSpinner(new SpinnerNumberModel(0, 0, 100_000, 15));
    JCheckBox trackTime = new JCheckBox(Messages.get("challenge.steps.track.time"));
    minutes.setEnabled(false);
    trackTime.addActionListener(event -> minutes.setEnabled(trackTime.isSelected()));
    JPanel form = new JPanel(new GridBagLayout());
    addFormRow(form, 0, Messages.get("challenge.steps.form.title"), title);
    addFormRow(form, 1, Messages.get("challenge.steps.form.result"), result);
    addFormRow(
        form,
        2,
        Messages.get("challenge.steps.form.notes"),
        UiComponents.wrappingScrollPane(notes));
    JPanel time = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    time.add(trackTime);
    time.add(minutes);
    addFormRow(form, 3, Messages.get("challenge.steps.form.time"), time);
    int choice =
        JOptionPane.showConfirmDialog(
            this,
            form,
            Messages.get("challenge.steps.document"),
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE);
    if (choice != JOptionPane.OK_OPTION) return false;
    try {
      controller
          .demarcheService()
          .create(
              activeUserId(),
              new Demarche(
                  0,
                  challenge.id(),
                  title.getText().trim(),
                  LocalDateTime.now(),
                  (DemarcheResultat) result.getSelectedItem(),
                  notes.getText().trim(),
                  trackTime.isSelected() ? (Integer) minutes.getValue() : null));
      return true;
    } catch (RuntimeException exception) {
      showError(Messages.get("challenge.error.save.step"), exception);
      return false;
    }
  }

  private void resolveChallenge() {
    Defi selected = selectedChallenge();
    if (selected == null) return;
    try {
      controller.defiService().resolve(activeUserId(), selected.id());
      refresh();
    } catch (RuntimeException exception) {
      showError(Messages.get("challenge.error.resolve"), exception);
    }
  }

  private void abandonChallenge() {
    Defi selected = selectedChallenge();
    if (selected == null) return;
    JTextArea reason = new JTextArea(4, 28);
    reason.setLineWrap(true);
    reason.setWrapStyleWord(true);
    int choice =
        JOptionPane.showConfirmDialog(
            this,
            new Object[] {
              Messages.get("challenge.abandon.prompt"), UiComponents.wrappingScrollPane(reason)
            },
            Messages.get("challenge.abandon.title"),
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE);
    if (choice != JOptionPane.OK_OPTION) return;
    try {
      controller.defiService().abandon(activeUserId(), selected.id(), reason.getText().trim());
      refresh();
    } catch (RuntimeException exception) {
      showError(Messages.get("challenge.error.abandon"), exception);
    }
  }

  private void deleteChallenge() {
    Defi selected = selectedChallenge();
    if (selected == null) return;
    int choice =
        JOptionPane.showConfirmDialog(
            this,
            Messages.format("challenge.delete.confirm", selected.titre()),
            Messages.get("challenge.delete.title"),
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);
    if (choice != JOptionPane.YES_OPTION) return;
    try {
      if (!controller.defiService().delete(activeUserId(), selected.id()))
        throw new IllegalStateException(Messages.get("challenge.error.missing"));
      refresh();
    } catch (RuntimeException exception) {
      showError(Messages.get("challenge.error.delete"), exception);
    }
  }

  private long activeUserId() {
    return utilisateurService
        .findActive()
        .orElseThrow(() -> new IllegalStateException(Messages.get("common.profile.missing")))
        .id();
  }

  private Defi selectedChallenge() {
    int row = table.getSelectedRow();
    if (row < 0) {
      JOptionPane.showMessageDialog(
          this,
          Messages.get("challenge.selection.prompt"),
          Messages.get("challenge.selection.empty"),
          JOptionPane.INFORMATION_MESSAGE);
      return null;
    }
    return tableModel.valueAt(table.convertRowIndexToModel(row));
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

  private void showError(String title, Throwable exception) {
    JOptionPane.showMessageDialog(
        this,
        Messages.format("common.error.details", title, exception.getMessage()),
        Messages.get("common.error"),
        JOptionPane.ERROR_MESSAGE);
  }

  private Throwable rootCause(Throwable exception) {
    Throwable current = exception;
    while (current.getCause() != null) current = current.getCause();
    return current;
  }

  private String escape(String text) {
    return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
  }

  private static final class DefiTableModel extends AbstractTableModel {
    private final String[] columns = {
      Messages.get("challenge.column.title"),
      Messages.get("challenge.column.status"),
      Messages.get("challenge.column.difficulty"),
      Messages.get("challenge.column.category"),
      Messages.get("challenge.column.updated")
    };
    private List<Defi> values = List.of();

    void setValues(List<Defi> values) {
      this.values = List.copyOf(values);
      fireTableDataChanged();
    }

    Defi valueAt(int row) {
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
    public Object getValueAt(int row, int column) {
      Defi value = values.get(row);
      return switch (column) {
        case 0 -> value.titre();
        case 1 -> statusLabel(value.statut());
        case 2 -> value.difficulte() + "/5";
        case 3 -> value.categorie();
        default -> value.dateMaj().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
      };
    }
  }
}
