package com.skilltrack.ui;

import com.skilltrack.controller.AppController;
import com.skilltrack.model.Defi;
import com.skilltrack.model.Methode;
import com.skilltrack.service.MarkdownExporter;
import com.skilltrack.service.UtilisateurService;
import com.skilltrack.util.ValidationException;
import java.awt.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

public final class MethodsPanel extends JPanel {
  private static final DateTimeFormatter UPDATED_DATE_FORMAT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy");
  private final InlineMessage statusMessage = new InlineMessage();
  private final AppController controller;
  private final UtilisateurService utilisateurService;
  private final MethodTableModel tableModel = new MethodTableModel();
  private final JTable table = new JTable(tableModel);
  private final TableRowSorter<MethodTableModel> sorter = new TableRowSorter<>(tableModel);
  private final JTextField search = new JTextField(22);
  private List<Defi> challenges = List.of();
  private SwingWorker<LoadedMethods, Void> activeRefresh;

  public MethodsPanel(AppController controller, UtilisateurService utilisateurService) {
    this.controller = controller;
    this.utilisateurService = utilisateurService;
    // The reserved message line under the header already separates it from the content.
    setLayout(new BorderLayout(0, DesignTokens.SPACE_S));
    setOpaque(false);

    JPanel header = new JPanel(new BorderLayout(DesignTokens.SPACE_M, DesignTokens.SPACE_M));
    header.setOpaque(false);
    JPanel headings = new JPanel();
    headings.setOpaque(false);
    headings.setLayout(new BoxLayout(headings, BoxLayout.Y_AXIS));
    JLabel title = new JLabel(Messages.get("method.title"));
    title.setFont(DesignTokens.pageTitleFont());
    JLabel subtitle = new JLabel(Messages.get("method.subtitle"));
    subtitle.setForeground(DesignTokens.muted());
    headings.add(title);
    headings.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
    headings.add(subtitle);

    JPanel actions = UiComponents.flowRight(8);
    JButton refresh = new JButton(Messages.get("common.refresh"));
    UiComponents.withIcon(refresh, AppIcon.Name.REFRESH, Messages.get("common.refresh"));
    refresh.addActionListener(event -> refresh());
    JButton create = new JButton(Messages.get("method.create"));
    UiComponents.withIcon(create, AppIcon.Name.PLUS, Messages.get("method.create"));
    UiComponents.primary(create);
    create.addActionListener(event -> editMethod(null));
    actions.add(refresh);
    actions.add(create);
    header.add(headings, BorderLayout.WEST);
    header.add(actions, BorderLayout.EAST);

    JPanel controls = UiComponents.flowLeft(DesignTokens.SPACE_S);
    search.putClientProperty("JTextField.placeholderText", Messages.get("method.search"));
    search.getAccessibleContext().setAccessibleName(Messages.get("method.search"));
    controls.add(search);
    JPanel top = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
    top.setOpaque(false);
    top.add(header, BorderLayout.NORTH);
    top.add(controls, BorderLayout.SOUTH);
    JPanel pageTop = new JPanel(new BorderLayout(0, DesignTokens.SPACE_S));
    pageTop.setOpaque(false);
    pageTop.add(top, BorderLayout.NORTH);
    pageTop.add(InlineMessage.reservedLine(statusMessage), BorderLayout.SOUTH);
    add(pageTop, BorderLayout.NORTH);

    table.setRowHeight(40);
    table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    table.getTableHeader().setReorderingAllowed(false);
    UiComponents.leftAlignedHeader(table);
    table.setAutoCreateRowSorter(false);
    table.setRowSorter(sorter);
    configureTableRenderers();
    table.getAccessibleContext().setAccessibleName(Messages.get("method.list"));
    table.addMouseListener(
        new java.awt.event.MouseAdapter() {
          @Override
          public void mouseClicked(java.awt.event.MouseEvent event) {
            if (event.getClickCount() == 2 && table.getSelectedRow() >= 0) editSelected();
          }
        });
    JScrollPane scroll = new JScrollPane(table);
    scroll.setBorder(DesignTokens.outline());
    add(scroll, BorderLayout.CENTER);

    JPanel rowActions = UiComponents.flowLeft(8);
    JButton edit = new JButton(Messages.get("common.edit"));
    UiComponents.withIcon(edit, AppIcon.Name.EDIT, Messages.get("common.edit"));
    edit.addActionListener(event -> editSelected());
    JButton export = new JButton(Messages.get("method.export"));
    UiComponents.withIcon(export, AppIcon.Name.EXPORT, Messages.get("method.export"));
    export.addActionListener(event -> exportSelected());
    JButton delete = new JButton(Messages.get("common.delete"));
    UiComponents.danger(delete);
    UiComponents.withIcon(delete, AppIcon.Name.DELETE, Messages.get("common.delete"));
    delete.addActionListener(event -> deleteSelected());
    rowActions.add(edit);
    rowActions.add(export);
    rowActions.add(delete);
    add(rowActions, BorderLayout.SOUTH);

    search
        .getDocument()
        .addDocumentListener(
            new DocumentListener() {
              public void insertUpdate(DocumentEvent event) {
                applyFilter();
              }

              public void removeUpdate(DocumentEvent event) {
                applyFilter();
              }

              public void changedUpdate(DocumentEvent event) {
                applyFilter();
              }
            });
    statusMessage.dismissOn(table, search);
    refresh();
  }

  private void configureTableRenderers() {
    table
        .getColumnModel()
        .getColumn(3)
        .setCellRenderer(
            new DefaultTableCellRenderer() {
              @Override
              protected void setValue(Object value) {
                setText(
                    value instanceof LocalDateTime dateTime
                        ? dateTime.format(UPDATED_DATE_FORMAT)
                        : "");
              }
            });
  }

  void refresh() {
    if (activeRefresh != null && !activeRefresh.isDone()) {
      activeRefresh.cancel(true);
    }
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    SwingWorker<LoadedMethods, Void> worker =
        new SwingWorker<>() {
          @Override
          protected LoadedMethods doInBackground() {
            long userId =
                utilisateurService
                    .findActive()
                    .orElseThrow(
                        () -> new IllegalStateException(Messages.get("common.profile.missing")))
                    .id();
            List<Defi> userChallenges = controller.defiService().findAll(userId);
            List<Methode> methods = controller.methodeService().findAll(userId);
            Map<Long, String> titles =
                userChallenges.stream().collect(Collectors.toMap(Defi::id, Defi::titre));
            return new LoadedMethods(methods, userChallenges, titles);
          }

          @Override
          protected void done() {
            if (isCancelled() || activeRefresh != this) return;
            setCursor(Cursor.getDefaultCursor());
            try {
              LoadedMethods loaded = get();
              challenges = loaded.challenges();
              tableModel.setValues(loaded.methods(), loaded.challengeTitles());
              applyFilter();
              statusMessage.clearError();
            } catch (Exception exception) {
              showError(Messages.get("method.error.load"), rootCause(exception));
            }
          }
        };
    activeRefresh = worker;
    worker.execute();
  }

  private void applyFilter() {
    String query = search.getText().trim();
    sorter.setRowFilter(
        query.isEmpty()
            ? null
            : RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(query), 0, 1));
  }

  private void editSelected() {
    MethodRow selected = selectedMethod();
    if (selected != null) editMethod(selected.methode());
  }

  private void editMethod(Methode existing) {
    if (challenges.isEmpty()) {
      statusMessage.info(Messages.get("method.challenge.required"));
      return;
    }
    JComboBox<Defi> challenge = new JComboBox<>(challenges.toArray(Defi[]::new));
    challenge.setRenderer((list, value, index, selected, focused) -> {
      JLabel label = new JLabel(value == null ? "" : value.titre());
      if (selected) {
        label.setOpaque(true);
        label.setBackground(list.getSelectionBackground());
        label.setForeground(list.getSelectionForeground());
      }
      return label;
    });
    if (existing != null)
      challenges.stream()
          .filter(value -> value.id() == existing.defiId())
          .findFirst()
          .ifPresent(challenge::setSelectedItem);
    JTextField name = new JTextField(existing == null ? "" : existing.nom(), 28);
    JTextArea description = new JTextArea(existing == null ? "" : existing.description(), 4, 28);
    JTextArea snippet = new JTextArea(existing == null ? "" : existing.snippet(), 5, 28);
    JTextArea sources = new JTextArea(existing == null ? "" : existing.sources(), 3, 28);
    description.setLineWrap(true);
    description.setWrapStyleWord(true);
    sources.setLineWrap(true);
    sources.setWrapStyleWord(true);
    JCheckBox validated =
        new JCheckBox(
            Messages.get("method.form.validated"), existing != null && existing.validee());
    JPanel form = new JPanel(new GridBagLayout());
    addFormRow(form, 0, Messages.get("method.column.challenge"), challenge);
    addFormRow(form, 1, Messages.get("method.form.name"), name);
    addFormRow(
        form,
        2,
        Messages.get("method.form.description"),
        UiComponents.wrappingScrollPane(description));
    addFormRow(
        form, 3, Messages.get("method.form.snippet"), UiComponents.wrappingScrollPane(snippet));
    addFormRow(
        form, 4, Messages.get("method.form.sources"), UiComponents.wrappingScrollPane(sources));
    addFormRow(form, 5, Messages.get("method.form.validation"), validated);
    try {
      boolean saved =
          InlineMessage.showForm(
              this,
              form,
              Messages.get(existing == null ? "method.form.create" : "method.form.edit"),
              InlineMessage.byKeyword(
                  "défi",
                  challenge,
                  "nom",
                  name,
                  "extrait",
                  snippet,
                  "sources",
                  sources,
                  "description",
                  description),
              () -> {
                Defi selectedChallenge = (Defi) challenge.getSelectedItem();
                if (selectedChallenge == null)
                  throw new ValidationException(Messages.get("method.challenge.select"));
                java.util.Optional<Long> stepId =
                    existing == null || existing.defiId() != selectedChallenge.id()
                        ? java.util.Optional.empty()
                        : existing.demarcheId();
                LocalDateTime now = LocalDateTime.now();
                Methode value =
                    new Methode(
                        existing == null ? 0 : existing.id(),
                        selectedChallenge.id(),
                        stepId,
                        name.getText().trim(),
                        description.getText().trim(),
                        snippet.getText().trim(),
                        sources.getText().trim(),
                        validated.isSelected(),
                        existing == null ? now : existing.dateCreation(),
                        now);
                long userId = activeUserId();
                if (existing == null) controller.methodeService().create(userId, value);
                else controller.methodeService().update(userId, value);
              });
      if (!saved) return;
      statusMessage.success(Messages.get("method.saved"));
      refresh();
    } catch (RuntimeException exception) {
      showError(Messages.get("method.error.save"), exception);
    }
  }

  private void exportSelected() {
    MethodRow selected = selectedMethod();
    if (selected == null) return;
    JFileChooser chooser = new JFileChooser();
    chooser.setDialogTitle(Messages.get("method.export.title"));
    String safeName = selected.methode().nom().replaceAll("[\\\\/:*?\"<>|]", "_").trim();
    if (safeName.isEmpty() || safeName.replace("_", "").isEmpty()) safeName = "method";
    chooser.setSelectedFile(new java.io.File(safeName + ".md"));
    if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
    Path destination = Path.of(chooser.getSelectedFile().toURI());
    if (Files.exists(destination)
        && JOptionPane.showConfirmDialog(
                this,
                destination.getFileName().toString(),
                Messages.get("method.export.title"),
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE)
            != JOptionPane.YES_OPTION) {
      return;
    }
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        new MarkdownExporter().export(selected.methode(), destination);
        return null;
      }

      @Override
      protected void done() {
        setCursor(Cursor.getDefaultCursor());
        try {
          get();
          statusMessage.success(Messages.get("method.export.success"));
        } catch (Exception exception) {
          showError(Messages.get("method.error.export"), rootCause(exception));
        }
      }
    }.execute();
  }

  private void deleteSelected() {
    MethodRow selected = selectedMethod();
    if (selected == null) return;
    if (JOptionPane.showConfirmDialog(
            this,
            Messages.format("method.delete.confirm", selected.methode().nom()),
            Messages.get("method.delete.title"),
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE)
        != JOptionPane.YES_OPTION) return;
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        if (!controller.methodeService().delete(activeUserId(), selected.methode().id()))
          throw new IllegalStateException(Messages.get("method.error.missing"));
        return null;
      }

      @Override
      protected void done() {
        setCursor(Cursor.getDefaultCursor());
        try {
          get();
          statusMessage.success(Messages.get("method.deleted"));
          refresh();
        } catch (Exception exception) {
          showError(Messages.get("method.error.delete"), rootCause(exception));
        }
      }
    }.execute();
  }

  private MethodRow selectedMethod() {
    int row = table.getSelectedRow();
    if (row < 0) {
      statusMessage.info(Messages.get("method.selection.prompt"));
      return null;
    }

    return tableModel.valueAt(table.convertRowIndexToModel(row));
  }

  private long activeUserId() {
    return utilisateurService
        .findActive()
        .orElseThrow(() -> new IllegalStateException(Messages.get("common.profile.missing")))
        .id();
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

  private record LoadedMethods(
      List<Methode> methods, List<Defi> challenges, Map<Long, String> challengeTitles) {}

  private record MethodRow(Methode methode, String challengeTitle) {}

  private static final class MethodTableModel extends AbstractTableModel {
    private final String[] columns = {
      Messages.get("method.column.name"),
      Messages.get("method.column.challenge"),
      Messages.get("method.column.status"),
      Messages.get("method.column.updated")
    };
    private List<MethodRow> values = List.of();

    void setValues(List<Methode> methods, Map<Long, String> challengeTitles) {
      values =
          methods.stream()
              .map(method ->
                  new MethodRow(
                      method,
                      challengeTitles.getOrDefault(
                          method.defiId(), Messages.get("challenge.missing"))))
              .toList();
      fireTableDataChanged();
    }

    MethodRow valueAt(int row) {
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
      return columnIndex == 3 ? LocalDateTime.class : String.class;
    }

    @Override
    public Object getValueAt(int row, int column) {
      MethodRow value = values.get(row);
      return switch (column) {
        case 0 -> value.methode().nom();
        case 1 -> value.challengeTitle();
        case 2 ->
            value.methode().validee()
                ? Messages.get("method.status.validated")
                : Messages.get("method.status.improve");
        default -> value.methode().dateMaj();
      };
    }
  }
}
