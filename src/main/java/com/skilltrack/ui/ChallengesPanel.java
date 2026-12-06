package com.skilltrack.ui;

import com.skilltrack.controller.AppController;
import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import com.skilltrack.model.Demarche;
import com.skilltrack.model.DemarcheResultat;
import com.skilltrack.model.TemplateStyle;
import com.skilltrack.service.UtilisateurService;
import com.skilltrack.service.WeeklyJournalAggregator;
import com.skilltrack.util.HtmlSanitizer;
import com.skilltrack.util.ValidationException;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DropTargetAdapter;
import java.awt.dnd.DropTargetDragEvent;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.dnd.DropTargetEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.geom.Ellipse2D;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

/**
 * Notion-inspired 3-column Kanban challenge board (Not Yet, In Progress, Completed) with native
 * Swing Drag & Drop, inline quick-add, Top-3 Focus pinning, and instant toggle to Table view.
 */
public final class ChallengesPanel extends JPanel {
  private static final DateTimeFormatter DATE_FORMAT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
  private static final DateTimeFormatter UPDATED_DATE_FORMAT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy");
  private static final DataFlavor DEFI_ID_FLAVOR =
      new DataFlavor(Long.class, "SkillTrack Challenge ID");
  private static final Color COLOR_TODO = new Color(100, 116, 139);
  private static final Color COLOR_DONE = new Color(16, 185, 129);
  private static final Color COLOR_STAR = new Color(245, 158, 11);

  private final AppController controller;
  private final UtilisateurService utilisateurService;
  private final DefiTableModel tableModel = new DefiTableModel();
  private final JTable table = new JTable(tableModel);
  private final TableRowSorter<DefiTableModel> sorter = new TableRowSorter<>(tableModel);
  private final JTextField search = new JTextField(18);
  private final JComboBox<String> statusFilter = new JComboBox<>();
  private final JToggleButton focusOnlyToggle = new JToggleButton();
  private final JButton archivesButton = new JButton();
  private final JToggleButton kanbanViewBtn = new JToggleButton(Messages.get("kanban.view.board"));
  private final JToggleButton tableViewBtn = new JToggleButton(Messages.get("kanban.view.table"));
  private final CardLayout viewCards = new CardLayout();
  private final JPanel viewContainer = new JPanel(viewCards);
  private final JPanel tableRowActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
  private final JScrollPane tableScroll;
  private final JLabel subtitleLabel = new JLabel(Messages.get("challenge.subtitle"));
  private final Map<DefiStatut, KanbanColumn> kanbanColumns = new EnumMap<>(DefiStatut.class);

  private List<Defi> allChallenges = List.of();
  private Set<Long> focusedIds = Set.of();
  private Map<Long, Integer> minutesByDefi = Map.of();
  private SwingWorker<LoadedBoard, Void> activeRefresh;

  public ChallengesPanel(AppController controller, UtilisateurService utilisateurService) {
    this.controller = controller;
    this.utilisateurService = utilisateurService;
    setLayout(new BorderLayout(0, 16));
    setOpaque(false);

    // Header
    JPanel header = new JPanel(new BorderLayout(12, 12));
    header.setOpaque(false);
    JPanel headings = new JPanel();
    headings.setOpaque(false);
    headings.setLayout(new BoxLayout(headings, BoxLayout.Y_AXIS));
    JLabel title = new JLabel(Messages.get("challenge.title"));
    title.setFont(title.getFont().deriveFont(Font.BOLD, 26f));
    subtitleLabel.setForeground(AppThemePalette.currentPalette().muted());
    headings.add(title);
    headings.add(Box.createVerticalStrut(4));
    headings.add(subtitleLabel);

    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    actions.setOpaque(false);

    ButtonGroup viewGroup = new ButtonGroup();
    kanbanViewBtn.setIcon(new AppIcon(AppIcon.Name.KANBAN, 16));
    tableViewBtn.setIcon(new AppIcon(AppIcon.Name.LIST, 16));
    kanbanViewBtn.setSelected(true);
    viewGroup.add(kanbanViewBtn);
    viewGroup.add(tableViewBtn);
    kanbanViewBtn.addActionListener(event -> switchView(true));
    tableViewBtn.addActionListener(event -> switchView(false));

    JButton refresh = new JButton(Messages.get("common.refresh"));
    UiComponents.withIcon(refresh, AppIcon.Name.REFRESH, Messages.get("common.refresh"));
    refresh.setToolTipText(Messages.get("common.refresh"));
    refresh.addActionListener(event -> refresh());
    JButton create = new JButton(Messages.get("challenge.create"));
    UiComponents.withIcon(create, AppIcon.Name.PLUS, Messages.get("challenge.create"));
    create.setToolTipText(Messages.get("challenge.create"));
    create.putClientProperty("JButton.buttonType", "roundRect");
    create.addActionListener(event -> createChallenge(DefiStatut.OUVERT));

    actions.add(kanbanViewBtn);
    actions.add(tableViewBtn);
    actions.add(refresh);
    actions.add(create);
    header.add(headings, BorderLayout.WEST);
    header.add(actions, BorderLayout.EAST);

    // Controls strip
    JPanel controls = new JPanel(new BorderLayout(10, 0));
    controls.setOpaque(false);
    JPanel leftControls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    leftControls.setOpaque(false);
    search.putClientProperty("JTextField.placeholderText", Messages.get("challenge.search"));
    search.getAccessibleContext().setAccessibleName(Messages.get("challenge.search"));
    statusFilter.addItem(Messages.get("common.all.statuses"));
    for (DefiStatut status : DefiStatut.values()) statusFilter.addItem(statusLabel(status));
    statusFilter.getAccessibleContext().setAccessibleName(Messages.get("challenge.column.status"));
    statusFilter.setVisible(false);

    focusOnlyToggle.setText(Messages.format("kanban.focus.counter", 0));
    focusOnlyToggle.setIcon(new AppIcon(AppIcon.Name.STAR, COLOR_STAR, 15));
    focusOnlyToggle.setToolTipText(Messages.get("kanban.focus.only"));
    focusOnlyToggle.addActionListener(event -> rebuildBoardAndFilters());

    leftControls.add(search);
    leftControls.add(statusFilter);
    leftControls.add(focusOnlyToggle);

    JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    rightControls.setOpaque(false);
    archivesButton.setText(Messages.format("kanban.archives.button", 0));
    archivesButton.addActionListener(event -> showArchivesDialog());
    rightControls.add(archivesButton);

    controls.add(leftControls, BorderLayout.WEST);
    controls.add(rightControls, BorderLayout.EAST);

    JPanel top = new JPanel(new BorderLayout(0, 12));
    top.setOpaque(false);
    top.add(header, BorderLayout.NORTH);
    top.add(controls, BorderLayout.SOUTH);
    add(top, BorderLayout.NORTH);

    // 1. Kanban Board View (Default)
    JPanel kanbanBoard = new JPanel(new GridLayout(1, 3, 14, 14));
    kanbanBoard.setOpaque(false);
    KanbanColumn todoCol =
        new KanbanColumn(DefiStatut.OUVERT, Messages.get("kanban.column.todo"), COLOR_TODO, true);
    KanbanColumn doingCol =
        new KanbanColumn(
            DefiStatut.EN_COURS,
            Messages.get("kanban.column.doing"),
            AppThemePalette.currentPalette().accent(),
            true);
    KanbanColumn doneCol =
        new KanbanColumn(DefiStatut.RÉSOLU, Messages.get("kanban.column.done"), COLOR_DONE, false);
    kanbanColumns.put(DefiStatut.OUVERT, todoCol);
    kanbanColumns.put(DefiStatut.EN_COURS, doingCol);
    kanbanColumns.put(DefiStatut.RÉSOLU, doneCol);
    kanbanBoard.add(todoCol);
    kanbanBoard.add(doingCol);
    kanbanBoard.add(doneCol);

    // 2. Classic Table View
    table.setRowHeight(48);
    table.setIntercellSpacing(new Dimension(0, 0));
    table.getTableHeader().setReorderingAllowed(false);
    table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    table.setAutoCreateRowSorter(false);
    table.setRowSorter(sorter);
    configureTableRenderers();
    table.getAccessibleContext().setAccessibleName(Messages.get("challenge.list"));
    table.addMouseListener(
        new MouseAdapter() {
          @Override
          public void mouseClicked(MouseEvent event) {
            if (event.getClickCount() == 2 && table.getSelectedRow() >= 0) {
              Defi selected = selectedChallenge();
              if (selected != null) showDetails(selected);
            }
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
                Defi selected = selectedChallenge();
                if (selected != null) showDetails(selected);
              }
            });
    tableScroll = new JScrollPane(table);
    tableScroll.setBorder(AppThemePalette.scrollPaneBorder(AppThemePalette.currentStyle()));

    tableRowActions.setOpaque(false);
    JButton details = new JButton(Messages.get("challenge.details"));
    UiComponents.withIcon(details, AppIcon.Name.DETAILS, Messages.get("challenge.details"));
    details.addActionListener(event -> {
      Defi selected = selectedChallenge();
      if (selected != null) showDetails(selected);
    });
    JButton edit = new JButton(Messages.get("common.edit"));
    UiComponents.withIcon(edit, AppIcon.Name.EDIT, Messages.get("common.edit"));
    edit.addActionListener(event -> {
      Defi selected = selectedChallenge();
      if (selected != null) showChallengeEditor(selected, selected.statut());
    });
    JButton step = new JButton(Messages.get("challenge.step.add"));
    UiComponents.withIcon(step, AppIcon.Name.PLUS, Messages.get("challenge.step.add"));
    step.addActionListener(event -> {
      Defi selected = selectedChallenge();
      if (selected != null && showStepEditor(selected)) refresh();
    });
    JButton resolve = new JButton(Messages.get("challenge.resolve"));
    UiComponents.withIcon(resolve, AppIcon.Name.CHECK, Messages.get("challenge.resolve"));
    resolve.addActionListener(event -> {
      Defi selected = selectedChallenge();
      if (selected != null) handleMoveToStatus(selected, DefiStatut.RÉSOLU);
    });
    JButton abandon = new JButton(Messages.get("challenge.abandon"));
    UiComponents.withIcon(abandon, AppIcon.Name.CLOSE, Messages.get("challenge.abandon"));
    abandon.addActionListener(event -> {
      Defi selected = selectedChallenge();
      if (selected != null) abandonChallenge(selected);
    });
    JButton delete = new JButton(Messages.get("common.delete"));
    UiComponents.withIcon(delete, AppIcon.Name.DELETE, Messages.get("common.delete"));
    delete.addActionListener(event -> {
      Defi selected = selectedChallenge();
      if (selected != null) deleteChallenge(selected);
    });
    tableRowActions.add(details);
    tableRowActions.add(edit);
    tableRowActions.add(step);
    tableRowActions.add(resolve);
    tableRowActions.add(abandon);
    tableRowActions.add(delete);

    JPanel tableWrapper = new JPanel(new BorderLayout(0, 12));
    tableWrapper.setOpaque(false);
    tableWrapper.add(tableScroll, BorderLayout.CENTER);
    tableWrapper.add(tableRowActions, BorderLayout.SOUTH);

    viewContainer.setOpaque(false);
    viewContainer.add(kanbanBoard, "KANBAN");
    viewContainer.add(tableWrapper, "TABLE");
    viewCards.show(viewContainer, "KANBAN");
    add(viewContainer, BorderLayout.CENTER);

    search
        .getDocument()
        .addDocumentListener(
            new DocumentListener() {
              public void insertUpdate(DocumentEvent event) {
                rebuildBoardAndFilters();
              }

              public void removeUpdate(DocumentEvent event) {
                rebuildBoardAndFilters();
              }

              public void changedUpdate(DocumentEvent event) {
                rebuildBoardAndFilters();
              }
            });
    statusFilter.addActionListener(event -> applyTableFilters());
    refresh();
  }

  private void switchView(boolean kanban) {
    viewCards.show(viewContainer, kanban ? "KANBAN" : "TABLE");
    statusFilter.setVisible(!kanban);
    revalidate();
    repaint();
  }

  void refreshThemeColors() {
    AppThemePalette.Palette palette = AppThemePalette.currentPalette();
    subtitleLabel.setForeground(palette.muted());
    tableScroll.setBorder(AppThemePalette.scrollPaneBorder(AppThemePalette.currentStyle()));
    kanbanColumns.get(DefiStatut.EN_COURS).setAccentColor(palette.accent());
    for (KanbanColumn col : kanbanColumns.values()) {
      col.refreshThemeColors();
    }
    rebuildKanbanColumns();
    revalidate();
    repaint();
  }

  void refresh() {
    if (activeRefresh != null && !activeRefresh.isDone()) {
      activeRefresh.cancel(true);
    }
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    SwingWorker<LoadedBoard, Void> worker =
        new SwingWorker<>() {
          @Override
          protected LoadedBoard doInBackground() {
            long userId = activeUserId();
            List<Defi> challenges = controller.defiService().findAll(userId);
            Set<Long> focus = controller.defiService().findFocusedIds(userId);
            Map<Long, Integer> minutes = controller.demarcheService().sumMinutesByDefi(userId);
            return new LoadedBoard(challenges, focus, minutes);
          }

          @Override
          protected void done() {
            if (isCancelled() || activeRefresh != this) return;
            setCursor(Cursor.getDefaultCursor());
            try {
              LoadedBoard loaded = get();
              allChallenges = loaded.challenges();
              focusedIds = loaded.focusedIds();
              minutesByDefi = loaded.minutesByDefi();
              tableModel.setValues(allChallenges);
              rebuildBoardAndFilters();
            } catch (Exception exception) {
              showError(Messages.get("challenge.error.load"), rootCause(exception));
            }
          }
        };
    activeRefresh = worker;
    worker.execute();
  }

  private void rebuildBoardAndFilters() {
    long activeFocusCount =
        allChallenges.stream()
            .filter(d ->
                focusedIds.contains(d.id())
                    && (d.statut() == DefiStatut.OUVERT || d.statut() == DefiStatut.EN_COURS))
            .count();
    focusOnlyToggle.setText(Messages.format("kanban.focus.counter", activeFocusCount));
    long archivedCount =
        allChallenges.stream().filter(d -> d.statut() == DefiStatut.ABANDONNÉ).count();
    archivesButton.setText(Messages.format("kanban.archives.button", archivedCount));
    applyTableFilters();
    rebuildKanbanColumns();
  }

  private void rebuildKanbanColumns() {
    String query = search.getText().trim().toLowerCase(Locale.ROOT);
    boolean focusOnly = focusOnlyToggle.isSelected();

    Comparator<Defi> cardOrder =
        Comparator.comparing((Defi d) -> !focusedIds.contains(d.id()))
            .thenComparing(Defi::dateMaj, Comparator.reverseOrder());

    for (DefiStatut colStatus :
        new DefiStatut[] {DefiStatut.OUVERT, DefiStatut.EN_COURS, DefiStatut.RÉSOLU}) {
      List<Defi> items =
          allChallenges.stream()
              .filter(d -> d.statut() == colStatus)
              .filter(d -> !focusOnly || focusedIds.contains(d.id()))
              .filter(d ->
                  query.isEmpty()
                      || d.titre().toLowerCase(Locale.ROOT).contains(query)
                      || (d.categorie() != null
                          && d.categorie().toLowerCase(Locale.ROOT).contains(query)))
              .sorted(cardOrder)
              .toList();
      kanbanColumns.get(colStatus).setCards(items);
    }
  }

  private void applyTableFilters() {
    List<RowFilter<Object, Object>> filters = new ArrayList<>();
    String query = search.getText().trim();
    if (!query.isEmpty())
      filters.add(RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(query), 0, 3));
    if (statusFilter.getSelectedIndex() > 0) {
      String status = statusLabel(DefiStatut.values()[statusFilter.getSelectedIndex() - 1]);
      filters.add(RowFilter.regexFilter("^" + java.util.regex.Pattern.quote(status) + "$", 1));
    }
    if (focusOnlyToggle.isSelected()) {
      filters.add(
          new RowFilter<>() {
            @Override
            public boolean include(Entry<? extends Object, ? extends Object> entry) {
              int modelRow = (Integer) entry.getIdentifier();
              Defi defi = tableModel.valueAt(modelRow);
              return focusedIds.contains(defi.id());
            }
          });
    }
    sorter.setRowFilter(filters.isEmpty() ? null : RowFilter.andFilter(filters));
  }

  private void quickCreateTask(DefiStatut columnStatus, String rawTitle) {
    String title = rawTitle == null ? "" : rawTitle.trim();
    if (title.isEmpty()) return;
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        long userId = activeUserId();
        LocalDateTime now = LocalDateTime.now();
        Defi created =
            Defi.builder()
                .userId(userId)
                .titre(title)
                .description("")
                .categorie(Messages.get("challenge.category.default"))
                .statut(columnStatus)
                .difficulte(2)
                .dateCreation(now)
                .dateMaj(now)
                .build();
        controller.defiService().create(created);
        return null;
      }

      @Override
      protected void done() {
        setCursor(Cursor.getDefaultCursor());
        try {
          get();
          refresh();
        } catch (Exception exception) {
          showError(Messages.get("challenge.error.save"), rootCause(exception));
        }
      }
    }.execute();
  }

  private void toggleFocus(Defi defi) {
    boolean nextFocus = !focusedIds.contains(defi.id());
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        controller.defiService().setFocus(activeUserId(), defi.id(), nextFocus);
        return null;
      }

      @Override
      protected void done() {
        setCursor(Cursor.getDefaultCursor());
        try {
          get();
          refresh();
        } catch (Exception exception) {
          Throwable cause = rootCause(exception);
          JOptionPane.showMessageDialog(
              ChallengesPanel.this,
              cause.getMessage(),
              Messages.get("kanban.focus.limit.title"),
              JOptionPane.INFORMATION_MESSAGE);
        }
      }
    }.execute();
  }

  private void handleMoveToStatusById(long defiId, DefiStatut targetStatus) {
    allChallenges.stream()
        .filter(d -> d.id() == defiId)
        .findFirst()
        .ifPresent(defi -> handleMoveToStatus(defi, targetStatus));
  }

  private void handleMoveToStatus(Defi defi, DefiStatut targetStatus) {
    if (defi.statut() == targetStatus) return;
    if (targetStatus == DefiStatut.RÉSOLU) {
      setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
      new SwingWorker<Boolean, Void>() {
        @Override
        protected Boolean doInBackground() {
          return controller.demarcheService().hasSuccessfulStep(activeUserId(), defi.id());
        }

        @Override
        protected void done() {
          setCursor(Cursor.getDefaultCursor());
          try {
            if (get()) {
              executeMove(defi.id(), DefiStatut.RÉSOLU, null, null);
            } else {
              promptQuickResolve(defi);
            }
          } catch (Exception exception) {
            showError(Messages.get("challenge.error.resolve"), rootCause(exception));
          }
        }
      }.execute();
    } else {
      executeMove(defi.id(), targetStatus, null, null);
    }
  }

  private void promptQuickResolve(Defi defi) {
    JTextField noteField = new JTextField(Messages.get("kanban.drop.resolve.default"), 28);
    noteField.selectAll();
    JSpinner minutesSpinner = new JSpinner(new SpinnerNumberModel(15, 0, 10_000, 5));

    JPanel form = new JPanel(new GridBagLayout());
    addFormRow(form, 0, Messages.get("kanban.drop.resolve.prompt"), noteField);
    addFormRow(form, 1, Messages.get("kanban.drop.resolve.minutes"), minutesSpinner);

    int choice =
        JOptionPane.showConfirmDialog(
            this,
            form,
            Messages.get("kanban.drop.resolve.title") + " — " + defi.titre(),
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE);
    if (choice != JOptionPane.OK_OPTION) return;
    String note = noteField.getText().trim();
    if (note.isEmpty()) note = Messages.get("kanban.drop.resolve.default");
    int mins = (Integer) minutesSpinner.getValue();
    executeMove(defi.id(), DefiStatut.RÉSOLU, note, mins > 0 ? mins : null);
  }

  private void executeMove(
      long defiId, DefiStatut targetStatus, String quickResolveNote, Integer quickMinutes) {
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        long userId = activeUserId();
        if (targetStatus == DefiStatut.RÉSOLU && quickResolveNote != null) {
          controller
              .demarcheService()
              .create(
                  userId,
                  new Demarche(
                      0,
                      defiId,
                      quickResolveNote,
                      LocalDateTime.now(),
                      DemarcheResultat.SUCCÈS,
                      "",
                      quickMinutes));
        }
        controller.defiService().moveToStatus(userId, defiId, targetStatus);
        return null;
      }

      @Override
      protected void done() {
        setCursor(Cursor.getDefaultCursor());
        try {
          get();
          refresh();
        } catch (Exception exception) {
          showError(Messages.get("challenge.error.save"), rootCause(exception));
        }
      }
    }.execute();
  }

  private void showArchivesDialog() {
    List<Defi> archived =
        allChallenges.stream().filter(d -> d.statut() == DefiStatut.ABANDONNÉ).toList();
    JDialog dialog =
        new JDialog(
            SwingUtilities.getWindowAncestor(this),
            Messages.get("kanban.archives.title"),
            Dialog.ModalityType.APPLICATION_MODAL);
    JPanel root = new JPanel(new BorderLayout(0, 12));
    root.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

    if (archived.isEmpty()) {
      JLabel empty = new JLabel(Messages.get("kanban.archives.empty"));
      empty.setForeground(AppThemePalette.currentPalette().muted());
      root.add(empty, BorderLayout.CENTER);
    } else {
      DefaultListModel<Defi> model = new DefaultListModel<>();
      archived.forEach(model::addElement);
      JList<Defi> list = new JList<>(model);
      list.setCellRenderer((l, value, index, isSelected, cellHasFocus) -> {
        JLabel row =
            new JLabel(
                "<html><b>"
                    + HtmlSanitizer.escape(value.titre())
                    + "</b><br><span style='color:gray'>"
                    + HtmlSanitizer.escape(value.motifAbandon() == null ? "" : value.motifAbandon())
                    + "</span></html>");
        row.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        if (isSelected) {
          row.setOpaque(true);
          row.setBackground(l.getSelectionBackground());
          row.setForeground(l.getSelectionForeground());
        }
        return row;
      });
      root.add(new JScrollPane(list), BorderLayout.CENTER);

      JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
      JButton restore = new JButton(Messages.get("kanban.archives.restore"));
      restore.addActionListener(event -> {
        Defi selected = list.getSelectedValue();
        if (selected == null) return;
        dialog.dispose();
        handleMoveToStatus(selected, DefiStatut.OUVERT);
      });
      JButton delete = new JButton(Messages.get("common.delete"));
      delete.addActionListener(event -> {
        Defi selected = list.getSelectedValue();
        if (selected == null) return;
        dialog.dispose();
        deleteChallenge(selected);
      });
      JButton close = new JButton(Messages.get("common.close"));
      close.addActionListener(event -> dialog.dispose());
      buttons.add(restore);
      buttons.add(delete);
      buttons.add(close);
      root.add(buttons, BorderLayout.SOUTH);
    }

    if (archived.isEmpty()) {
      JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT));
      JButton close = new JButton(Messages.get("common.close"));
      close.addActionListener(event -> dialog.dispose());
      south.add(close);
      root.add(south, BorderLayout.SOUTH);
    }

    dialog.setContentPane(root);
    dialog.setSize(520, 380);
    dialog.setLocationRelativeTo(this);
    dialog.setVisible(true);
  }

  private void configureTableRenderers() {
    table
        .getColumnModel()
        .getColumn(2)
        .setCellRenderer(
            new DefaultTableCellRenderer() {
              @Override
              protected void setValue(Object value) {
                setText(value instanceof Integer diff ? diff + "/5" : "");
              }
            });
    table
        .getColumnModel()
        .getColumn(4)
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

  private void createChallenge(DefiStatut initialStatus) {
    showChallengeEditor(null, initialStatus);
  }

  private void showChallengeEditor(Defi existing, DefiStatut defaultStatus) {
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
    difficulty.setSelectedItem(existing == null ? 2 : existing.difficulte());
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
    status.setSelectedItem(
        existing == null
            ? (defaultStatus == null ? DefiStatut.OUVERT : defaultStatus)
            : existing.statut());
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

  private void showDetails(Defi selected) {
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
                + HtmlSanitizer.escape(statusLabel(selected.statut()))
                + "</b> &nbsp;·&nbsp; "
                + HtmlSanitizer.escape(selected.categorie())
                + " &nbsp;·&nbsp; "
                + HtmlSanitizer.escape(Messages.get("challenge.form.difficulty"))
                + " "
                + selected.difficulte()
                + "/5<br><br>"
                + HtmlSanitizer.escape(
                        selected.description() == null || selected.description().isBlank()
                            ? Messages.get("challenge.details.no.description")
                            : selected.description())
                    .replace("\n", "<br>")
                + (selected.motifAbandon() == null || selected.motifAbandon().isBlank()
                    ? ""
                    : "<br><br><b>"
                        + HtmlSanitizer.escape(Messages.get("challenge.form.abandon.reason"))
                        + ":</b> "
                        + HtmlSanitizer.escape(selected.motifAbandon()).replace("\n", "<br>"))
                + "</html>");
    content.add(summary, BorderLayout.NORTH);
    DefaultListModel<Demarche> steps = new DefaultListModel<>();
    JList<Demarche> stepList = new JList<>(steps);
    stepList.setCellRenderer((list, step, index, selectedValue, focused) -> {
      JLabel label =
          new JLabel(
              "<html><b>"
                  + HtmlSanitizer.escape(step.description())
                  + "</b><br>"
                  + step.date().format(DATE_FORMAT)
                  + " · "
                  + HtmlSanitizer.escape(resultLabel(step.resultat()))
                  + (step.tempsPasseMin() == null ? "" : " · " + step.tempsPasseMin() + " min")
                  + (step.notes() == null || step.notes().isBlank()
                      ? ""
                      : "<br>" + HtmlSanitizer.escape(step.notes()).replace("\n", "<br>"))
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
    AtomicBoolean stepsModified = new AtomicBoolean(false);
    JButton addStep = new JButton(Messages.get("challenge.steps.add"));
    UiComponents.withIcon(addStep, AppIcon.Name.PLUS, Messages.get("challenge.steps.add"));
    addStep.addActionListener(event -> {
      if (showStepEditor(selected)) {
        stepsModified.set(true);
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
    if (stepsModified.get()) refresh();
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
    JSpinner minutes = new JSpinner(new SpinnerNumberModel(15, 0, 100_000, 15));
    JCheckBox trackTime = new JCheckBox(Messages.get("challenge.steps.track.time"), true);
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

  private void abandonChallenge(Defi selected) {
    String motif =
        JOptionPane.showInputDialog(
            this,
            Messages.get("challenge.abandon.prompt"),
            Messages.get("challenge.abandon.title"),
            JOptionPane.PLAIN_MESSAGE);
    if (motif == null) return;
    try {
      controller.defiService().abandon(activeUserId(), selected.id(), motif);
      refresh();
    } catch (RuntimeException exception) {
      showError(Messages.get("challenge.error.abandon"), exception);
    }
  }

  private void deleteChallenge(Defi selected) {
    if (JOptionPane.showConfirmDialog(
            this,
            Messages.format("challenge.delete.confirm", selected.titre()),
            Messages.get("challenge.delete.title"),
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE)
        != JOptionPane.YES_OPTION) return;
    try {
      if (!controller.defiService().delete(activeUserId(), selected.id()))
        throw new IllegalStateException(Messages.get("challenge.error.missing"));
      refresh();
    } catch (RuntimeException exception) {
      showError(Messages.get("challenge.error.delete"), exception);
    }
  }

  private Defi selectedChallenge() {
    int viewRow = table.getSelectedRow();
    if (viewRow < 0) {
      JOptionPane.showMessageDialog(
          this,
          Messages.get("challenge.select"),
          Messages.get("challenge.none.selected"),
          JOptionPane.INFORMATION_MESSAGE);
      return null;
    }
    return tableModel.valueAt(table.convertRowIndexToModel(viewRow));
  }

  private long activeUserId() {
    return utilisateurService
        .findActive()
        .orElseThrow(() -> new IllegalStateException(Messages.get("common.profile.missing")))
        .id();
  }

  private void addFormRow(JPanel form, int row, String label, Component field) {
    GridBagConstraints lc = new GridBagConstraints();
    lc.gridx = 0;
    lc.gridy = row;
    lc.anchor = GridBagConstraints.WEST;
    lc.insets = new Insets(5, 0, 8, 12);
    form.add(new JLabel(label), lc);
    GridBagConstraints fc = new GridBagConstraints();
    fc.gridx = 1;
    fc.gridy = row;
    fc.weightx = 1;
    fc.fill = GridBagConstraints.HORIZONTAL;
    fc.insets = new Insets(0, 0, 8, 0);
    form.add(field, fc);
  }

  private Throwable rootCause(Throwable exception) {
    Throwable current = exception;
    while (current.getCause() != null) current = current.getCause();
    return current;
  }

  private void showError(String title, Throwable exception) {
    JOptionPane.showMessageDialog(
        this,
        Messages.format("common.error.details", title, exception.getMessage()),
        Messages.get("common.error"),
        JOptionPane.ERROR_MESSAGE);
  }

  private record LoadedBoard(
      List<Defi> challenges, Set<Long> focusedIds, Map<Long, Integer> minutesByDefi) {}

  /** Single Kanban column with drag-over highlight, scrollable card stack, and inline quick-add. */
  private final class KanbanColumn extends JPanel {
    private final DefiStatut status;
    private final JPanel cardsList = new ColumnListPanel();
    private final JLabel countBadge = new JLabel("0");
    private final JScrollPane cardsScroll;
    private final ColorDot headerDot;
    private Color accentColor;
    private boolean dragOver;

    KanbanColumn(DefiStatut status, String title, Color accentColor, boolean allowQuickAdd) {
      this.status = status;
      this.accentColor = accentColor;
      setLayout(new BorderLayout(0, 10));
      setBackground(AppThemePalette.currentPalette().sidebar());
      setBorder(AppThemePalette.cardBorder(AppThemePalette.currentStyle(), false, 12, 12, 12, 12));

      JPanel header = new JPanel(new BorderLayout(8, 0));
      header.setOpaque(false);
      JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
      left.setOpaque(false);
      headerDot = new ColorDot(accentColor);
      JLabel heading = new JLabel(title);
      heading.setFont(heading.getFont().deriveFont(Font.BOLD, 14f));
      left.add(headerDot);
      left.add(heading);

      countBadge.setFont(countBadge.getFont().deriveFont(Font.BOLD, 11.5f));
      countBadge.setForeground(AppThemePalette.currentPalette().muted());
      countBadge.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));

      header.add(left, BorderLayout.WEST);
      header.add(countBadge, BorderLayout.EAST);
      add(header, BorderLayout.NORTH);

      cardsList.setOpaque(false);
      cardsList.setLayout(new BoxLayout(cardsList, BoxLayout.Y_AXIS));
      cardsScroll = new JScrollPane(cardsList);
      cardsScroll.setBorder(BorderFactory.createEmptyBorder());
      cardsScroll.setOpaque(false);
      cardsScroll.getViewport().setOpaque(false);
      cardsScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
      cardsScroll.getVerticalScrollBar().setUnitIncrement(16);
      add(cardsScroll, BorderLayout.CENTER);

      if (allowQuickAdd) {
        add(buildQuickAddBox(), BorderLayout.SOUTH);
      }

      installDropTarget(this);
      installDropTarget(cardsList);
      installDropTarget(cardsScroll.getViewport());
    }

    void setAccentColor(Color color) {
      this.accentColor = color;
      headerDot.setColor(color);
    }

    void refreshThemeColors() {
      setBackground(AppThemePalette.currentPalette().sidebar());
      countBadge.setForeground(AppThemePalette.currentPalette().muted());
      setBorder(
          AppThemePalette.cardBorder(AppThemePalette.currentStyle(), dragOver, 12, 12, 12, 12));
    }

    void setCards(List<Defi> items) {
      countBadge.setText(String.valueOf(items.size()));
      cardsList.removeAll();
      if (items.isEmpty()) {
        JLabel empty = new JLabel(Messages.get("kanban.column.empty"));
        empty.setForeground(AppThemePalette.currentPalette().muted());
        empty.setFont(empty.getFont().deriveFont(Font.ITALIC, 11.5f));
        empty.setBorder(BorderFactory.createEmptyBorder(14, 6, 14, 6));
        empty.setAlignmentX(LEFT_ALIGNMENT);
        cardsList.add(empty);
      } else {
        for (Defi defi : items) {
          KanbanCard card = new KanbanCard(defi);
          card.setAlignmentX(LEFT_ALIGNMENT);
          cardsList.add(card);
          cardsList.add(Box.createVerticalStrut(12));
        }
      }
      cardsList.revalidate();
      cardsList.repaint();
    }

    private JPanel buildQuickAddBox() {
      JPanel wrapper = new JPanel(new CardLayout());
      wrapper.setOpaque(false);
      CardLayout layout = (CardLayout) wrapper.getLayout();

      JButton trigger = new JButton(Messages.get("kanban.quick.add"));
      trigger.setHorizontalAlignment(SwingConstants.LEFT);
      trigger.putClientProperty("JButton.buttonType", "borderless");
      trigger.setForeground(AppThemePalette.currentPalette().muted());

      JTextField input = new JTextField();
      input.putClientProperty(
          "JTextField.placeholderText", Messages.get("kanban.quick.placeholder"));
      input.addActionListener(event -> {
        String text = input.getText().trim();
        input.setText("");
        layout.show(wrapper, "BTN");
        if (!text.isEmpty()) {
          quickCreateTask(status, text);
        }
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
      if (this.dragOver == over) return;
      this.dragOver = over;
      setBorder(AppThemePalette.cardBorder(AppThemePalette.currentStyle(), over, 12, 12, 12, 12));
      repaint();
    }

    private void installDropTarget(Component target) {
      new DropTarget(
          target,
          DnDConstants.ACTION_MOVE,
          new DropTargetAdapter() {
            @Override
            public void dragEnter(DropTargetDragEvent dtde) {
              if (dtde.isDataFlavorSupported(DEFI_ID_FLAVOR)) {
                dtde.acceptDrag(DnDConstants.ACTION_MOVE);
                setDragOver(true);
              } else {
                dtde.rejectDrag();
              }
            }

            @Override
            public void dragExit(DropTargetEvent dte) {
              setDragOver(false);
            }

            @Override
            public void drop(DropTargetDropEvent dtde) {
              setDragOver(false);
              if (!dtde.isDataFlavorSupported(DEFI_ID_FLAVOR)) {
                dtde.rejectDrop();
                return;
              }
              dtde.acceptDrop(DnDConstants.ACTION_MOVE);
              try {
                Long defiId = (Long) dtde.getTransferable().getTransferData(DEFI_ID_FLAVOR);
                dtde.dropComplete(true);
                if (defiId != null) {
                  SwingUtilities.invokeLater(() -> handleMoveToStatusById(defiId, status));
                }
              } catch (Exception exception) {
                dtde.dropComplete(false);
              }
            }
          },
          true);
    }
  }

  /** Rounded draggable task card with a clear status accent and lightweight metadata. */
  private final class KanbanCard extends JPanel {
    private Point pressOrigin;
    private boolean dragStarted;
    private final Color statusAccent;

    KanbanCard(Defi defi) {
      TemplateStyle style = AppThemePalette.currentStyle();
      AppThemePalette.Palette palette = AppThemePalette.forStyle(style);
      boolean focused = focusedIds.contains(defi.id());
      int totalMinutes = minutesByDefi.getOrDefault(defi.id(), 0);
      statusAccent = statusAccent(defi.statut());

      setLayout(new BorderLayout(0, 12));
      setBackground(palette.surface());
      setBorder(AppThemePalette.cardBorder(style, focused, 13, 15, 13, 13));
      setMaximumSize(new Dimension(Integer.MAX_VALUE, 205));
      setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
      setTransferHandler(new DefiTransferHandler(defi.id()));

      // Top row: Status + focus + difficulty + menu
      JPanel topRow = new JPanel(new BorderLayout(6, 0));
      topRow.setOpaque(false);

      JPanel leftMeta = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
      leftMeta.setOpaque(false);
      String statusLabel =
          switch (defi.statut()) {
            case OUVERT -> Messages.get("kanban.column.todo");
            case EN_COURS -> Messages.get("kanban.column.doing");
            case RÉSOLU -> Messages.get("kanban.column.done");
            case ABANDONNÉ -> Messages.get("challenge.status.abandoned");
          };
      PillLabel status =
          new PillLabel(statusLabel, tint(statusAccent, palette.dark() ? 48 : 24), statusAccent);
      status.setFont(status.getFont().deriveFont(Font.BOLD, 9.5f));
      leftMeta.add(status);
      if (defi.statut() != DefiStatut.RÉSOLU) {
        JButton starBtn = new JButton(focused ? "★" : "☆");
        starBtn.setForeground(focused ? COLOR_STAR : palette.muted());
        starBtn.setFont(starBtn.getFont().deriveFont(Font.BOLD, 14f));
        starBtn.setMargin(new Insets(0, 2, 0, 2));
        starBtn.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 2));
        starBtn.setContentAreaFilled(false);
        starBtn.setFocusPainted(false);
        starBtn.setToolTipText(Messages.get("kanban.focus.toggle.tooltip"));
        starBtn.addActionListener(event -> toggleFocus(defi));
        leftMeta.add(starBtn);
      }

      PillLabel diffLabel =
          new PillLabel(
              Messages.format("kanban.card.difficulty", defi.difficulte()),
              tint(palette.border(), palette.dark() ? 150 : 100),
              palette.muted());
      diffLabel.setFont(diffLabel.getFont().deriveFont(Font.BOLD, 9.5f));
      leftMeta.add(diffLabel);

      JButton menuBtn = new JButton(new AppIcon(AppIcon.Name.MORE, palette.muted(), 16));
      menuBtn.setMargin(new Insets(0, 0, 0, 0));
      menuBtn.setPreferredSize(new Dimension(28, 28));
      menuBtn.setBorder(BorderFactory.createEmptyBorder());
      menuBtn.setContentAreaFilled(true);
      menuBtn.setBackground(palette.surface());
      menuBtn.setFocusPainted(false);
      menuBtn.setToolTipText(Messages.get("kanban.card.menu"));
      menuBtn.getAccessibleContext().setAccessibleName(Messages.get("kanban.card.menu"));
      menuBtn.addActionListener(event -> showCardMenu(defi, menuBtn));

      topRow.add(leftMeta, BorderLayout.WEST);
      topRow.add(menuBtn, BorderLayout.EAST);

      // Middle: Title
      JLabel title =
          new JLabel(
              "<html><body style='width:220px'>"
                  + HtmlSanitizer.escape(defi.titre())
                  + "</body></html>");
      title.setFont(title.getFont().deriveFont(Font.BOLD, 15f));
      title.setForeground(palette.text());
      JPanel titleAndDescription = new JPanel();
      titleAndDescription.setOpaque(false);
      titleAndDescription.setLayout(new BoxLayout(titleAndDescription, BoxLayout.Y_AXIS));
      titleAndDescription.add(title);
      if (defi.description() != null && !defi.description().isBlank()) {
        String descriptionText = defi.description().trim().replaceAll("\\s+", " ");
        if (descriptionText.length() > 96)
          descriptionText = descriptionText.substring(0, 93) + "...";
        JTextArea description = new JTextArea(descriptionText);
        description.setEditable(false);
        description.setFocusable(false);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        description.setOpaque(false);
        description.setForeground(palette.muted());
        description.setFont(description.getFont().deriveFont(Font.PLAIN, 10.5f));
        description.setPreferredSize(new Dimension(220, 30));
        description.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        titleAndDescription.add(Box.createVerticalStrut(5));
        titleAndDescription.add(description);
      }

      // Bottom: Category pill + time badge + quick move arrows
      JPanel bottomRow = new JPanel(new BorderLayout(6, 0));
      bottomRow.setOpaque(false);

      JPanel pills = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
      pills.setOpaque(false);
      if (defi.categorie() != null && !defi.categorie().isBlank()) {
        PillLabel cat =
            new PillLabel(
                defi.categorie(),
                tint(palette.accent(), palette.dark() ? 55 : 28),
                palette.accent());
        cat.setFont(cat.getFont().deriveFont(Font.BOLD, 9.5f));
        pills.add(cat);
      }
      if (totalMinutes > 0) {
        JLabel time = new JLabel("⏱ " + WeeklyJournalAggregator.formatMinutes(totalMinutes));
        time.setFont(time.getFont().deriveFont(Font.PLAIN, 10.5f));
        time.setForeground(palette.muted());
        pills.add(time);
      }

      JPanel arrows = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
      arrows.setOpaque(false);
      DefiStatut leftTarget = previousStatus(defi.statut());
      DefiStatut rightTarget = nextStatus(defi.statut());
      if (leftTarget != null) {
        JButton leftBtn = microArrowButton("←", Messages.get("kanban.card.move.left"), palette);
        leftBtn.addActionListener(event -> handleMoveToStatus(defi, leftTarget));
        arrows.add(leftBtn);
      }
      if (rightTarget != null) {
        JButton rightBtn = microArrowButton("→", Messages.get("kanban.card.move.right"), palette);
        rightBtn.addActionListener(event -> handleMoveToStatus(defi, rightTarget));
        arrows.add(rightBtn);
      }

      bottomRow.add(pills, BorderLayout.WEST);
      bottomRow.add(arrows, BorderLayout.EAST);

      add(topRow, BorderLayout.NORTH);
      add(titleAndDescription, BorderLayout.CENTER);
      add(bottomRow, BorderLayout.SOUTH);

      MouseAdapter clickAndDragInit =
          new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
              pressOrigin = event.getPoint();
              dragStarted = false;
            }

            @Override
            public void mouseClicked(MouseEvent event) {
              if (event.getClickCount() == 2) {
                showDetails(defi);
              }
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
      for (Component child : titleAndDescription.getComponents()) {
        child.addMouseListener(clickAndDragInit);
        child.addMouseMotionListener(dragStarter);
      }
      titleAndDescription.addMouseListener(clickAndDragInit);
      titleAndDescription.addMouseMotionListener(dragStarter);
    }

    private JButton microArrowButton(
        String symbol, String tooltip, AppThemePalette.Palette palette) {
      JButton btn = new JButton(symbol);
      btn.setFont(btn.getFont().deriveFont(Font.BOLD, 12f));
      btn.setForeground(palette.muted());
      btn.setMargin(new Insets(1, 5, 1, 5));
      btn.setBorder(BorderFactory.createEmptyBorder(2, 5, 2, 5));
      btn.setContentAreaFilled(false);
      btn.setFocusPainted(false);
      btn.setToolTipText(tooltip);
      return btn;
    }

    private DefiStatut previousStatus(DefiStatut status) {
      return switch (status) {
        case EN_COURS -> DefiStatut.OUVERT;
        case RÉSOLU -> DefiStatut.EN_COURS;
        default -> null;
      };
    }

    private DefiStatut nextStatus(DefiStatut status) {
      return switch (status) {
        case OUVERT -> DefiStatut.EN_COURS;
        case EN_COURS -> DefiStatut.RÉSOLU;
        default -> null;
      };
    }

    @Override
    protected void paintComponent(Graphics graphics) {
      super.paintComponent(graphics);
      Graphics2D g = (Graphics2D) graphics.create();
      try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(statusAccent);
        g.fillRoundRect(0, 15, 4, Math.max(12, getHeight() - 30), 4, 4);
      } finally {
        g.dispose();
      }
    }
  }

  private Color statusAccent(DefiStatut status) {
    return switch (status) {
      case OUVERT -> COLOR_TODO;
      case EN_COURS -> AppThemePalette.currentPalette().accent();
      case RÉSOLU -> COLOR_DONE;
      case ABANDONNÉ -> AppThemePalette.currentPalette().muted();
    };
  }

  private static Color tint(Color color, int alpha) {
    return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
  }

  private static final class PillLabel extends JLabel {
    private final Color fill;

    PillLabel(String text, Color fill, Color foreground) {
      super(text);
      this.fill = fill;
      setForeground(foreground);
      setOpaque(false);
      setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics.create();
      try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(fill);
        g.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
      } finally {
        g.dispose();
      }
      super.paintComponent(graphics);
    }
  }

  private void showCardMenu(Defi defi, Component invoker) {
    JPopupMenu menu = new JPopupMenu();
    JMenuItem details = new JMenuItem(Messages.get("challenge.details"));
    details.addActionListener(e -> showDetails(defi));
    JMenuItem edit = new JMenuItem(Messages.get("common.edit"));
    edit.addActionListener(e -> showChallengeEditor(defi, defi.statut()));
    JMenuItem addStep = new JMenuItem(Messages.get("challenge.step.add"));
    addStep.addActionListener(e -> {
      if (showStepEditor(defi)) refresh();
    });
    menu.add(details);
    menu.add(edit);
    menu.add(addStep);
    menu.addSeparator();
    if (defi.statut() != DefiStatut.ABANDONNÉ) {
      JMenuItem abandon = new JMenuItem(Messages.get("challenge.abandon"));
      abandon.addActionListener(e -> abandonChallenge(defi));
      menu.add(abandon);
    }
    JMenuItem delete = new JMenuItem(Messages.get("common.delete"));
    delete.addActionListener(e -> deleteChallenge(defi));
    menu.add(delete);
    menu.show(invoker, 0, invoker.getHeight());
  }

  private static final class DefiTransferHandler extends TransferHandler {
    private final long defiId;

    DefiTransferHandler(long defiId) {
      this.defiId = defiId;
    }

    @Override
    public int getSourceActions(JComponent c) {
      return MOVE;
    }

    @Override
    protected Transferable createTransferable(JComponent c) {
      return new Transferable() {
        @Override
        public DataFlavor[] getTransferDataFlavors() {
          return new DataFlavor[] {DEFI_ID_FLAVOR};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
          return DEFI_ID_FLAVOR.equals(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
          if (!DEFI_ID_FLAVOR.equals(flavor)) throw new UnsupportedFlavorException(flavor);
          return defiId;
        }
      };
    }
  }

  private static final class ColorDot extends JComponent {
    private Color color;

    ColorDot(Color color) {
      this.color = color == null ? Color.GRAY : color;
      setPreferredSize(new Dimension(10, 10));
      setMinimumSize(new Dimension(10, 10));
      setMaximumSize(new Dimension(10, 10));
      setOpaque(false);
    }

    void setColor(Color color) {
      this.color = color == null ? Color.GRAY : color;
      repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics.create();
      try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(color);
        g.fill(new Ellipse2D.Double(1, 1, 8, 8));
      } finally {
        g.dispose();
      }
    }
  }

  private static final class ColumnListPanel extends JPanel implements Scrollable {
    @Override
    public Dimension getPreferredScrollableViewportSize() {
      return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
      return 16;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
      return Math.max(visibleRect.height - 16, 16);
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

  private static final class DefiTableModel extends AbstractTableModel {
    private final String[] columns = {
      Messages.get("challenge.column.title"),
      Messages.get("challenge.column.status"),
      Messages.get("challenge.column.difficulty"),
      Messages.get("challenge.column.category"),
      Messages.get("challenge.column.updated")
    };
    private List<Defi> values = List.of();

    void setValues(List<Defi> newValues) {
      values = List.copyOf(newValues);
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
    public Class<?> getColumnClass(int columnIndex) {
      return switch (columnIndex) {
        case 2 -> Integer.class;
        case 4 -> LocalDateTime.class;
        default -> String.class;
      };
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
      Defi challenge = values.get(rowIndex);
      return switch (columnIndex) {
        case 0 -> challenge.titre();
        case 1 -> statusLabel(challenge.statut());
        case 2 -> challenge.difficulte();
        case 3 -> challenge.categorie();
        default -> challenge.dateMaj();
      };
    }
  }
}
