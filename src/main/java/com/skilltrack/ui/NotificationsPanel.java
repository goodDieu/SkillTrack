package com.skilltrack.ui;

import com.skilltrack.controller.AppController;
import com.skilltrack.model.Notification;
import com.skilltrack.notification.NotificationDeliveryService;
import com.skilltrack.notification.NotificationSettingsStore;
import com.skilltrack.service.UtilisateurService;
import java.awt.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.IntConsumer;
import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

public final class NotificationsPanel extends JPanel {
  private static final DateTimeFormatter CREATED_DATE_FORMAT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
  private final InlineMessage statusMessage = new InlineMessage();
  private final AppController controller;
  private final UtilisateurService utilisateurService;
  private final NotificationTableModel tableModel = new NotificationTableModel();
  private final JTable table = new JTable(tableModel);
  private final TableRowSorter<NotificationTableModel> sorter = new TableRowSorter<>(tableModel);
  private final JPanel center = new JPanel(new CardLayout());
  private final JLabel emptyState =
      new JLabel(Messages.get("notification.empty"), SwingConstants.CENTER);
  private final NotificationSettingsStore notificationSettingsStore =
      new NotificationSettingsStore();
  private final NotificationDeliveryService notificationDeliveryService =
      new NotificationDeliveryService();
  private final IntConsumer onUnreadCount;
  private boolean initialLoadPending;
  private SwingWorker<RefreshResult, Void> activeRefresh;

  public NotificationsPanel(AppController controller, UtilisateurService utilisateurService) {
    this(controller, utilisateurService, true);
  }

  NotificationsPanel(
      AppController controller, UtilisateurService utilisateurService, boolean loadOnCreate) {
    this(controller, utilisateurService, loadOnCreate, count -> {});
  }

  /**
   * @param onUnreadCount receives, on the Swing thread, the number of unread notifications after
   *     each load: creation of reminders, marking as read, deletion
   */
  NotificationsPanel(
      AppController controller,
      UtilisateurService utilisateurService,
      boolean loadOnCreate,
      IntConsumer onUnreadCount) {
    this.controller = controller;
    this.onUnreadCount = onUnreadCount;
    this.utilisateurService = utilisateurService;
    initialLoadPending = !loadOnCreate;
    // The reserved message line under the header already separates it from the content.
    setLayout(new BorderLayout(0, DesignTokens.SPACE_S));
    setOpaque(false);

    JPanel header = new JPanel(new BorderLayout(DesignTokens.SPACE_M, DesignTokens.SPACE_M));
    header.setOpaque(false);
    JPanel headings = new JPanel();
    headings.setOpaque(false);
    headings.setLayout(new BoxLayout(headings, BoxLayout.Y_AXIS));
    JLabel title = new JLabel(Messages.get("notification.title"));
    title.setFont(DesignTokens.pageTitleFont());
    JLabel subtitle = new JLabel(Messages.get("notification.subtitle"));
    subtitle.setForeground(DesignTokens.muted());
    headings.add(title);
    headings.add(Box.createVerticalStrut(DesignTokens.SPACE_XS));
    headings.add(subtitle);
    JButton refresh = new JButton(Messages.get("common.refresh"));
    UiComponents.withIcon(refresh, AppIcon.Name.REFRESH, Messages.get("common.refresh"));
    refresh.setMargin(new Insets(4, 8, 4, 8));
    refresh.addActionListener(event -> refresh());
    header.add(headings, BorderLayout.WEST);
    JPanel refreshAction = UiComponents.flowRight(0);
    refreshAction.add(refresh);
    header.add(refreshAction, BorderLayout.EAST);
    JPanel pageTop = new JPanel(new BorderLayout(0, DesignTokens.SPACE_S));
    pageTop.setOpaque(false);
    pageTop.add(header, BorderLayout.NORTH);
    pageTop.add(InlineMessage.reservedLine(statusMessage), BorderLayout.SOUTH);
    add(pageTop, BorderLayout.NORTH);

    table.setRowHeight(40);
    table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    table.getTableHeader().setReorderingAllowed(false);
    UiComponents.leftAlignedHeader(table);
    table.setAutoCreateRowSorter(false);
    table.setRowSorter(sorter);
    table
        .getColumnModel()
        .getColumn(2)
        .setCellRenderer(
            new DefaultTableCellRenderer() {
              @Override
              protected void setValue(Object value) {
                setText(
                    value instanceof LocalDateTime dateTime
                        ? dateTime.format(CREATED_DATE_FORMAT)
                        : "");
              }
            });
    // The message is the content: it gets most of the width, the other columns stay compact.
    int[] widths = {110, 520, 150, 150};
    for (int column = 0; column < widths.length; column++) {
      table.getColumnModel().getColumn(column).setPreferredWidth(widths[column]);
    }
    table.getAccessibleContext().setAccessibleName(Messages.get("notification.list"));
    // Opening a notification (double click) marks it as read.
    table.addMouseListener(
        new java.awt.event.MouseAdapter() {
          @Override
          public void mouseClicked(java.awt.event.MouseEvent event) {
            if (event.getClickCount() != 2 || !SwingUtilities.isLeftMouseButton(event)) return;
            int row = table.rowAtPoint(event.getPoint());
            if (row < 0) return;
            Notification opened = tableModel.valueAt(table.convertRowIndexToModel(row));
            if (!opened.lu()) markRead(opened);
          }
        });
    JScrollPane scroll = new JScrollPane(table);
    scroll.setBorder(DesignTokens.outline());
    emptyState.setForeground(DesignTokens.muted());
    center.add(scroll, "list");
    center.add(emptyState, "empty");
    add(center, BorderLayout.CENTER);

    JPanel actions = UiComponents.flowLeft(8);
    JButton markRead = new JButton(Messages.get("notification.read"));
    UiComponents.withIcon(markRead, AppIcon.Name.CHECK, Messages.get("notification.read"));
    markRead.addActionListener(event -> markSelectedRead());
    JButton markAll = new JButton(Messages.get("notification.read.all"));
    UiComponents.withIcon(markAll, AppIcon.Name.CHECK, Messages.get("notification.read.all"));
    markAll.addActionListener(event -> markAllRead());
    JButton delete = new JButton(Messages.get("common.delete"));
    UiComponents.danger(delete);
    UiComponents.withIcon(delete, AppIcon.Name.DELETE, Messages.get("notification.delete"));
    delete.addActionListener(event -> deleteSelected());
    actions.add(markRead);
    actions.add(markAll);
    actions.add(delete);
    add(actions, BorderLayout.SOUTH);
    statusMessage.dismissOn(table);
    if (loadOnCreate) refresh();
  }

  void loadIfNeeded() {
    if (!initialLoadPending) return;
    initialLoadPending = false;
    refresh();
  }

  private void refresh() {
    if (activeRefresh != null && !activeRefresh.isDone()) {
      activeRefresh.cancel(true);
    }
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    SwingWorker<RefreshResult, Void> worker =
        new SwingWorker<>() {
          @Override
          protected RefreshResult doInBackground() {
            long userId = activeUserId();
            List<Notification> created =
                new java.util.ArrayList<>(
                    controller.notificationService().createDueObjectiveNotifications(userId));
            created.addAll(controller.notificationService().createWeeklyRecap(userId));
            List<NotificationDeliveryService.DeliveryFailure> failures =
                new java.util.ArrayList<>();
            if (!created.isEmpty()) {
              try {
                var settings = notificationSettingsStore.load();
                for (Notification notification : created) {
                  failures.addAll(
                      notificationDeliveryService.deliver(notification.message(), settings));
                }
              } catch (Exception exception) {
                String message =
                    exception.getMessage() == null || exception.getMessage().isBlank()
                        ? exception.getClass().getSimpleName()
                        : exception.getMessage();
                failures.add(new NotificationDeliveryService.DeliveryFailure("SETTINGS", message));
              }
            }
            return new RefreshResult(
                controller.notificationService().findAll(userId),
                controller.notificationService().countUnread(userId),
                failures);
          }

          @Override
          protected void done() {
            if (isCancelled() || activeRefresh != this) return;
            setCursor(Cursor.getDefaultCursor());
            try {
              RefreshResult result = get();
              List<Notification> notifications = result.notifications();
              tableModel.setValues(notifications);
              ((CardLayout) center.getLayout())
                  .show(center, notifications.isEmpty() ? "empty" : "list");
              statusMessage.clearError();
              onUnreadCount.accept(result.unread());
              if (!result.failures().isEmpty()) showDeliveryFailures(result.failures());
            } catch (Exception exception) {
              showError(Messages.get("notification.error.load"), rootCause(exception));
            }
          }
        };
    activeRefresh = worker;
    worker.execute();
  }

  private void showDeliveryFailures(List<NotificationDeliveryService.DeliveryFailure> failures) {
    String details =
        failures.stream()
            .map(failure -> failure.channel() + " : " + failure.message())
            .collect(java.util.stream.Collectors.joining("\n"));
    statusMessage.error(Messages.format("notification.delivery.partial", details));
  }

  private void markSelectedRead() {
    Notification selected = selectedNotification();
    if (selected == null) return;
    markRead(selected);
  }

  private void markRead(Notification selected) {
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        controller.notificationService().markRead(activeUserId(), selected.id());
        return null;
      }

      @Override
      protected void done() {
        setCursor(Cursor.getDefaultCursor());
        try {
          get();
          refresh();
        } catch (Exception exception) {
          showError(Messages.get("notification.error.mark.read"), rootCause(exception));
        }
      }
    }.execute();
  }

  private void markAllRead() {
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        controller.notificationService().markAllRead(activeUserId());
        return null;
      }

      @Override
      protected void done() {
        setCursor(Cursor.getDefaultCursor());
        try {
          get();
          refresh();
        } catch (Exception exception) {
          showError(Messages.get("notification.error.mark.all.read"), rootCause(exception));
        }
      }
    }.execute();
  }

  private void deleteSelected() {
    Notification selected = selectedNotification();
    if (selected == null) return;
    if (!UiComponents.confirmDestructive(
        this,
        Messages.get("notification.delete.confirm"),
        Messages.get("notification.delete.title"),
        "confirm.delete")) return;
    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        if (!controller.notificationService().delete(activeUserId(), selected.id()))
          throw new IllegalStateException(Messages.get("notification.error.missing"));
        return null;
      }

      @Override
      protected void done() {
        setCursor(Cursor.getDefaultCursor());
        try {
          get();
          refresh();
        } catch (Exception exception) {
          showError(Messages.get("notification.error.delete"), rootCause(exception));
        }
      }
    }.execute();
  }

  private Notification selectedNotification() {
    int row = table.getSelectedRow();
    if (row < 0) {
      statusMessage.info(Messages.get("notification.selection.prompt"));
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

  private Throwable rootCause(Throwable exception) {
    Throwable current = exception;
    while (current.getCause() != null) current = current.getCause();
    return current;
  }

  private void showError(String title, Throwable exception) {
    statusMessage.error(Messages.format("common.error.details", title, exception.getMessage()));
  }

  private static final class NotificationTableModel extends AbstractTableModel {
    private final String[] columns = {
      Messages.get("notification.column.state"),
      Messages.get("notification.column.message"),
      Messages.get("notification.column.date"),
      Messages.get("notification.column.channel")
    };
    private List<Notification> values = List.of();

    void setValues(List<Notification> values) {
      this.values = List.copyOf(values);
      fireTableDataChanged();
    }

    Notification valueAt(int row) {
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
      return columnIndex == 2 ? LocalDateTime.class : String.class;
    }

    @Override
    public Object getValueAt(int row, int column) {
      Notification value = values.get(row);
      return switch (column) {
        case 0 ->
            value.lu()
                ? Messages.get("notification.state.read")
                : Messages.get("notification.state.new");
        case 1 -> value.message();
        case 2 -> value.dateCreation();
        default -> channelLabel(value.canal());
      };
    }
  }

  /** Readable name of a delivery channel code stored with the notification. */
  static String channelLabel(String code) {
    if (code == null || code.isBlank()) return "";
    return switch (code) {
      case "IN_APP" -> Messages.get("notification.channel.in_app");
      case "EMAIL" -> Messages.get("notification.channel.email");
      case "TELEGRAM" -> Messages.get("notification.channel.telegram");
      case "TRAY" -> Messages.get("notification.channel.system");
      case "JOURNAL" -> Messages.get("notification.channel.file");
      default -> code;
    };
  }

  private record RefreshResult(
      List<Notification> notifications,
      int unread,
      List<NotificationDeliveryService.DeliveryFailure> failures) {}
}
