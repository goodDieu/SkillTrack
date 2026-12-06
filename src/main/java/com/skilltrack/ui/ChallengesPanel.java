package com.skilltrack.ui;

import com.skilltrack.controller.AppController;
import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import com.skilltrack.model.Demarche;
import com.skilltrack.model.DemarcheResultat;
import com.skilltrack.service.UtilisateurService;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.swing.AbstractAction;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

/**
 * Challenges screen: three-column Kanban board (to do, in progress, done) with drag and drop, quick
 * add and focus pins, plus a table view. Cards, columns and dialogs live in their own classes.
 */
public final class ChallengesPanel extends JPanel {
  private static final DateTimeFormatter UPDATED_DATE_FORMAT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy");

  private final AppController controller;
  private final UtilisateurService utilisateurService;
  private final ChallengeDialogs dialogs;
  private final ChallengeTableModel tableModel = new ChallengeTableModel();
  private final JTable table = new JTable(tableModel);
  private final TableRowSorter<ChallengeTableModel> sorter = new TableRowSorter<>(tableModel);
  private final JTextField search = new JTextField(20);
  private final JComboBox<String> statusFilter = new JComboBox<>();
  private final JToggleButton focusOnlyToggle = new JToggleButton();
  private final JButton archivesButton = new JButton();
  private final JToggleButton kanbanViewBtn = new JToggleButton(Messages.get("kanban.view.board"));
  private final JToggleButton tableViewBtn = new JToggleButton(Messages.get("kanban.view.table"));
  private final CardLayout viewCards = new CardLayout();
  private final JPanel viewContainer = new JPanel(viewCards);
  private final JScrollPane tableScroll;
  private final UiComponents.InlineMessage statusMessage = new UiComponents.InlineMessage();
  private final Map<DefiStatut, KanbanColumn> kanbanColumns = new EnumMap<>(DefiStatut.class);
  private final KanbanActions kanbanActions = new BoardActions();

  private List<Defi> allChallenges = List.of();
  private Set<Long> focusedIds = Set.of();
  private Map<Long, Integer> minutesByDefi = Map.of();
  private SwingWorker<LoadedBoard, Void> activeRefresh;

  public ChallengesPanel(AppController controller, UtilisateurService utilisateurService) {
    this.controller = controller;
    this.utilisateurService = utilisateurService;
    this.dialogs = new ChallengeDialogs(this, controller, utilisateurService, this::showError);
    setLayout(new BorderLayout(0, DesignTokens.SPACE_M));
    setOpaque(false);

    // Header
    JButton create = UiComponents.primary(new JButton(Messages.get("challenge.create")));
    create.setIcon(new AppIcon(AppIcon.Name.PLUS, DesignTokens.ICON_SIZE));
    create.addActionListener(event -> createChallenge());
    JPanel header =
        UiComponents.pageHeader(
            Messages.get("challenge.title"), Messages.get("challenge.subtitle"), create);

    // Toolbar: search, filters, view switch
    ButtonGroup viewGroup = new ButtonGroup();
    kanbanViewBtn.setIcon(new AppIcon(AppIcon.Name.KANBAN, DesignTokens.ICON_SIZE));
    tableViewBtn.setIcon(new AppIcon(AppIcon.Name.LIST, DesignTokens.ICON_SIZE));
    kanbanViewBtn.putClientProperty("JButton.buttonType", "segmented");
    tableViewBtn.putClientProperty("JButton.buttonType", "segmented");
    kanbanViewBtn.setSelected(true);
    viewGroup.add(kanbanViewBtn);
    viewGroup.add(tableViewBtn);
    kanbanViewBtn.addActionListener(event -> switchView(true));
    tableViewBtn.addActionListener(event -> switchView(false));

    search.putClientProperty("JTextField.placeholderText", Messages.get("challenge.search"));
    search.putClientProperty(
        "JTextField.leadingIcon",
        new AppIcon(AppIcon.Name.SEARCH, DesignTokens.muted(), DesignTokens.ICON_SIZE));
    search.putClientProperty("JTextField.showClearButton", true);
    search.getAccessibleContext().setAccessibleName(Messages.get("challenge.search"));
    statusFilter.addItem(Messages.get("common.all.statuses"));
    for (DefiStatut status : DefiStatut.values())
      statusFilter.addItem(ChallengeTexts.status(status));
    statusFilter.getAccessibleContext().setAccessibleName(Messages.get("challenge.column.status"));
    statusFilter.setVisible(false);

    focusOnlyToggle.setText(Messages.format("kanban.focus.counter", 0));
    focusOnlyToggle.setIcon(new AppIcon(AppIcon.Name.PIN, DesignTokens.ICON_SIZE));
    focusOnlyToggle.setToolTipText(Messages.get("kanban.focus.only"));
    focusOnlyToggle.addActionListener(event -> rebuildBoardAndFilters());

    JButton refresh = UiComponents.iconButton(AppIcon.Name.REFRESH, Messages.get("common.refresh"));
    refresh.addActionListener(event -> refresh());
    archivesButton.setText(Messages.format("kanban.archives.button", 0));
    archivesButton.addActionListener(event -> showArchivesDialog());

    JPanel leftControls = new JPanel(new FlowLayout(FlowLayout.LEFT, DesignTokens.SPACE_S, 0));
    leftControls.setOpaque(false);
    leftControls.add(search);
    leftControls.add(statusFilter);
    leftControls.add(focusOnlyToggle);
    JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, DesignTokens.SPACE_S, 0));
    rightControls.setOpaque(false);
    rightControls.add(archivesButton);
    rightControls.add(refresh);
    JPanel viewSwitch = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
    viewSwitch.setOpaque(false);
    viewSwitch.add(kanbanViewBtn);
    viewSwitch.add(tableViewBtn);
    rightControls.add(viewSwitch);
    JPanel controls = new JPanel(new BorderLayout(DesignTokens.SPACE_M, 0));
    controls.setOpaque(false);
    controls.add(leftControls, BorderLayout.WEST);
    controls.add(rightControls, BorderLayout.EAST);

    JPanel top = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
    top.setOpaque(false);
    top.add(header, BorderLayout.NORTH);
    top.add(controls, BorderLayout.CENTER);
    top.add(statusMessage, BorderLayout.SOUTH);
    add(top, BorderLayout.NORTH);

    // Kanban view (default)
    JPanel kanbanBoard =
        new JPanel(new GridLayout(1, 3, DesignTokens.SPACE_M, DesignTokens.SPACE_M));
    kanbanBoard.setOpaque(false);
    addColumn(kanbanBoard, DefiStatut.OUVERT, "kanban.column.todo", true);
    addColumn(kanbanBoard, DefiStatut.EN_COURS, "kanban.column.doing", true);
    addColumn(kanbanBoard, DefiStatut.RÉSOLU, "kanban.column.done", false);

    // Table view
    table.setRowHeight(40);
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
              withSelection(ChallengesPanel.this::showDetails);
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
                withSelection(ChallengesPanel.this::showDetails);
              }
            });
    tableScroll = new JScrollPane(table);
    tableScroll.setBorder(DesignTokens.outline());

    JPanel tableRowActions = new JPanel(new FlowLayout(FlowLayout.LEFT, DesignTokens.SPACE_S, 0));
    tableRowActions.setOpaque(false);
    tableRowActions.add(tableAction("challenge.details", this::showDetails));
    tableRowActions.add(tableAction("common.edit", defi -> editChallenge(defi)));
    tableRowActions.add(
        tableAction(
            "challenge.step.add",
            defi -> {
              if (dialogs.showStepEditor(defi, activeUserId())) refresh();
            }));
    tableRowActions.add(
        tableAction("challenge.resolve", defi -> handleMoveToStatus(defi, DefiStatut.RÉSOLU)));
    tableRowActions.add(tableAction("challenge.abandon", this::abandonChallenge));
    tableRowActions.add(UiComponents.danger(tableAction("common.delete", this::deleteChallenge)));

    JPanel tableWrapper = new JPanel(new BorderLayout(0, DesignTokens.SPACE_M));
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

  private void addColumn(JPanel board, DefiStatut status, String titleKey, boolean quickAdd) {
    KanbanColumn column = new KanbanColumn(status, Messages.get(titleKey), quickAdd, kanbanActions);
    kanbanColumns.put(status, column);
    board.add(column);
  }

  private JButton tableAction(String key, java.util.function.Consumer<Defi> action) {
    JButton button = new JButton(Messages.get(key));
    button.addActionListener(event -> withSelection(action));
    return button;
  }

  private void withSelection(java.util.function.Consumer<Defi> action) {
    Defi selected = selectedChallenge();
    if (selected != null) action.accept(selected);
  }

  private void switchView(boolean kanban) {
    viewCards.show(viewContainer, kanban ? "KANBAN" : "TABLE");
    statusFilter.setVisible(!kanban);
    revalidate();
    repaint();
  }

  void refreshThemeColors() {
    tableScroll.setBorder(DesignTokens.outline());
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
    for (var entry : kanbanColumns.entrySet()) {
      DefiStatut columnStatus = entry.getKey();
      List<Defi> items =
          allChallenges.stream()
              .filter(d -> d.statut() == columnStatus)
              .filter(d -> !focusOnly || focusedIds.contains(d.id()))
              .filter(d ->
                  query.isEmpty()
                      || d.titre().toLowerCase(Locale.ROOT).contains(query)
                      || (d.categorie() != null
                          && d.categorie().toLowerCase(Locale.ROOT).contains(query)))
              .sorted(cardOrder)
              .toList();
      entry.getValue().setCards(items, focusedIds, minutesByDefi);
    }
  }

  private void applyTableFilters() {
    List<RowFilter<Object, Object>> filters = new ArrayList<>();
    String query = search.getText().trim();
    if (!query.isEmpty())
      filters.add(RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(query), 0, 3));
    if (statusFilter.getSelectedIndex() > 0) {
      String status =
          ChallengeTexts.status(DefiStatut.values()[statusFilter.getSelectedIndex() - 1]);
      filters.add(RowFilter.regexFilter("^" + java.util.regex.Pattern.quote(status) + "$", 1));
    }
    if (focusOnlyToggle.isSelected()) {
      filters.add(
          new RowFilter<>() {
            @Override
            public boolean include(Entry<? extends Object, ? extends Object> entry) {
              int modelRow = (Integer) entry.getIdentifier();
              return focusedIds.contains(tableModel.valueAt(modelRow).id());
            }
          });
    }
    sorter.setRowFilter(filters.isEmpty() ? null : RowFilter.andFilter(filters));
  }

  private void quickCreateTask(DefiStatut columnStatus, String rawTitle) {
    String title = rawTitle == null ? "" : rawTitle.trim();
    if (title.isEmpty()) return;
    runInBackground(
        () -> {
          LocalDateTime now = LocalDateTime.now();
          controller
              .defiService()
              .create(
                  Defi.builder()
                      .userId(activeUserId())
                      .titre(title)
                      .description("")
                      .categorie(Messages.get("challenge.category.default"))
                      .statut(columnStatus)
                      .difficulte(2)
                      .dateCreation(now)
                      .dateMaj(now)
                      .build());
        },
        Messages.get("challenge.error.save"));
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
          statusMessage.info(rootCause(exception).getMessage());
        }
      }
    }.execute();
  }

  private void handleMoveToStatus(Defi defi, DefiStatut targetStatus) {
    if (defi.statut() == targetStatus) return;
    if (targetStatus != DefiStatut.RÉSOLU) {
      executeMove(defi.id(), targetStatus, null);
      return;
    }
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
            executeMove(defi.id(), DefiStatut.RÉSOLU, null);
          } else {
            ChallengeDialogs.QuickResolution resolution = dialogs.promptQuickResolve(defi);
            if (resolution != null) executeMove(defi.id(), DefiStatut.RÉSOLU, resolution);
          }
        } catch (Exception exception) {
          showError(Messages.get("challenge.error.resolve"), rootCause(exception));
        }
      }
    }.execute();
  }

  private void executeMove(
      long defiId, DefiStatut targetStatus, ChallengeDialogs.QuickResolution resolution) {
    runInBackground(
        () -> {
          long userId = activeUserId();
          if (targetStatus == DefiStatut.RÉSOLU && resolution != null) {
            controller
                .demarcheService()
                .create(
                    userId,
                    new Demarche(
                        0,
                        defiId,
                        resolution.note(),
                        LocalDateTime.now(),
                        DemarcheResultat.SUCCÈS,
                        "",
                        resolution.minutes()));
          }
          controller.defiService().moveToStatus(userId, defiId, targetStatus);
        },
        Messages.get("challenge.error.save"));
  }

  /** Runs a write operation off the Swing thread, then reloads the board. */
  private void runInBackground(Runnable work, String errorTitle) {
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        work.run();
        return null;
      }

      @Override
      protected void done() {
        setCursor(Cursor.getDefaultCursor());
        try {
          get();
          refresh();
        } catch (Exception exception) {
          showError(errorTitle, rootCause(exception));
        }
      }
    }.execute();
  }

  private void showArchivesDialog() {
    List<Defi> archived =
        allChallenges.stream().filter(d -> d.statut() == DefiStatut.ABANDONNÉ).toList();
    dialogs.showArchives(
        archived, defi -> handleMoveToStatus(defi, DefiStatut.OUVERT), this::deleteChallenge);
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

  private void createChallenge() {
    if (dialogs.showEditor(null, DefiStatut.OUVERT)) refresh();
  }

  private void editChallenge(Defi defi) {
    if (dialogs.showEditor(defi, defi.statut())) refresh();
  }

  private void showDetails(Defi selected) {
    if (dialogs.showDetails(selected, activeUserId())) refresh();
  }

  private void abandonChallenge(Defi selected) {
    String motif = dialogs.promptAbandonReason();
    if (motif == null) return;
    try {
      controller.defiService().abandon(activeUserId(), selected.id(), motif);
      refresh();
    } catch (RuntimeException exception) {
      showError(Messages.get("challenge.error.abandon"), exception);
    }
  }

  private void deleteChallenge(Defi selected) {
    if (!dialogs.confirmDelete(selected)) return;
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
      statusMessage.info(Messages.get("challenge.select"));
      return null;
    }
    return tableModel.valueAt(table.convertRowIndexToModel(viewRow));
  }

  private void showCardMenu(Defi defi, Component invoker) {
    JPopupMenu menu = new JPopupMenu();
    menu.add(menuItem("challenge.details", () -> showDetails(defi)));
    menu.add(menuItem("common.edit", () -> editChallenge(defi)));
    menu.add(
        menuItem(
            "challenge.step.add",
            () -> {
              if (dialogs.showStepEditor(defi, activeUserId())) refresh();
            }));
    menu.addSeparator();
    if (defi.statut() != DefiStatut.ABANDONNÉ) {
      menu.add(menuItem("challenge.abandon", () -> abandonChallenge(defi)));
    }
    JMenuItem delete = menuItem("common.delete", () -> deleteChallenge(defi));
    delete.setForeground(DesignTokens.danger());
    menu.add(delete);
    menu.show(invoker, 0, invoker.getHeight());
  }

  private static JMenuItem menuItem(String key, Runnable action) {
    JMenuItem item = new JMenuItem(Messages.get(key));
    item.addActionListener(event -> action.run());
    return item;
  }

  private long activeUserId() {
    return utilisateurService
        .findActive()
        .orElseThrow(() -> new IllegalStateException(Messages.get("common.profile.missing")))
        .id();
  }

  private static Throwable rootCause(Throwable exception) {
    Throwable current = exception;
    while (current.getCause() != null) current = current.getCause();
    return current;
  }

  private void showError(String title, Throwable exception) {
    statusMessage.error(Messages.format("common.error.details", title, exception.getMessage()));
  }

  private record LoadedBoard(
      List<Defi> challenges, Set<Long> focusedIds, Map<Long, Integer> minutesByDefi) {}

  private final class BoardActions implements KanbanActions {
    @Override
    public void quickCreate(DefiStatut status, String title) {
      quickCreateTask(status, title);
    }

    @Override
    public void move(Defi defi, DefiStatut target) {
      handleMoveToStatus(defi, target);
    }

    @Override
    public void moveById(long defiId, DefiStatut target) {
      allChallenges.stream()
          .filter(d -> d.id() == defiId)
          .findFirst()
          .ifPresent(defi -> handleMoveToStatus(defi, target));
    }

    @Override
    public void toggleFocus(Defi defi) {
      ChallengesPanel.this.toggleFocus(defi);
    }

    @Override
    public void showDetails(Defi defi) {
      ChallengesPanel.this.showDetails(defi);
    }

    @Override
    public void showMenu(Defi defi, Component invoker) {
      showCardMenu(defi, invoker);
    }
  }
}
