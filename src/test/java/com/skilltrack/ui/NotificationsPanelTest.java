package com.skilltrack.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.config.DatabaseManager;
import com.skilltrack.controller.AppController;
import com.skilltrack.dao.NotificationDaoJdbc;
import com.skilltrack.dao.UtilisateurDaoJdbc;
import com.skilltrack.model.Notification;
import com.skilltrack.service.UtilisateurService;
import java.awt.Component;
import java.awt.Container;
import java.awt.EventQueue;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import javax.swing.JButton;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The Notifications screen reports the unread count after every load and change. */
class NotificationsPanelTest {
  @TempDir Path tempDirectory;
  private Preferences testNode;
  private DatabaseManager database;
  private String realHome;

  @BeforeEach
  void setUp() {
    // Delivery settings are read from the data directory: never the real one.
    realHome = System.getProperty("user.home");
    System.setProperty("user.home", tempDirectory.resolve("home").toString());
    testNode = Preferences.userRoot().node("skilltrack-test-" + UUID.randomUUID());
    Messages.usePreferencesForTesting(testNode);
    AppThemePalette.usePreferencesForTesting(testNode);
  }

  @AfterEach
  void tearDown() throws Exception {
    System.setProperty("user.home", realHome);
    if (database != null) database.close();
    try {
      if (testNode != null && testNode.nodeExists("")) testNode.removeNode();
    } catch (BackingStoreException ignored) {
      // best effort
    } finally {
      Messages.resetPreferences();
      AppThemePalette.resetPreferences();
    }
  }

  @Test
  void reportsTheUnreadCountOfTheActiveProfileAfterLoadingAndMarkingAllRead() throws Exception {
    database = DatabaseManager.forPath(tempDirectory.resolve("skilltrack.db"));
    database.initialize();
    AppController controller = new AppController(database::openConnection);
    UtilisateurService users =
        new UtilisateurService(new UtilisateurDaoJdbc(database::openConnection));
    users.save("Awa", "awa@example.org", "Développeuse");
    long userId = users.findActive().orElseThrow().id();
    NotificationDaoJdbc dao = new NotificationDaoJdbc(database::openConnection);
    dao.create(notification(userId, false));
    dao.create(notification(userId, false));
    dao.create(notification(userId, true));
    // The weekly recap of this week is created by the load: mark it as already there and read.
    controller.notificationService().createWeeklyRecap(userId);
    controller.notificationService().markAllRead(userId);
    dao.create(notification(userId, false));
    dao.create(notification(userId, false));

    AtomicInteger reported = new AtomicInteger(-1);
    AtomicReference<NotificationsPanel> panel = new AtomicReference<>();
    EventQueue.invokeAndWait(() -> {
      NotificationsPanel built = new NotificationsPanel(controller, users, false, reported::set);
      panel.set(built);
      built.loadIfNeeded();
    });
    awaitReported(reported, 2);

    EventQueue.invokeAndWait(
        () -> findButton(panel.get(), Messages.get("notification.read.all")).doClick());
    awaitReported(reported, 0);
    assertThat(controller.notificationService().countUnread(userId)).isZero();
  }

  @Test
  void backgroundReloadKeepsTheSelectedNotificationAndTheScrollPosition() throws Exception {
    database = DatabaseManager.forPath(tempDirectory.resolve("skilltrack.db"));
    database.initialize();
    AppController controller = new AppController(database::openConnection);
    UtilisateurService users =
        new UtilisateurService(new UtilisateurDaoJdbc(database::openConnection));
    users.save("Awa", "awa@example.org", "Développeuse");
    long userId = users.findActive().orElseThrow().id();
    NotificationDaoJdbc dao = new NotificationDaoJdbc(database::openConnection);
    for (int index = 0; index < 40; index++) {
      dao.create(
          new Notification(
              0,
              userId,
              "INFO",
              "Rappel " + index,
              LocalDateTime.now().minusMinutes(100 - index),
              false,
              null,
              null,
              "IN_APP"));
    }
    AtomicInteger reported = new AtomicInteger(-1);
    AtomicReference<NotificationsPanel> panel = new AtomicReference<>();
    EventQueue.invokeAndWait(() -> {
      NotificationsPanel built = new NotificationsPanel(controller, users, false, reported::set);
      built.setSize(900, 500);
      panel.set(built);
      // Before the first visit the screen does not reload.
      built.reloadList();
      assertThat(built.isLoaded()).isFalse();
      built.loadIfNeeded();
    });
    // 40 notifications and the weekly recap created by the load.
    awaitReported(reported, 41);
    AtomicReference<Long> selectedId = new AtomicReference<>();
    AtomicInteger scrollY = new AtomicInteger();
    EventQueue.invokeAndWait(() -> {
      NotificationsPanel shown = panel.get();
      layout(shown);
      shown.tableForTest().setRowSelectionInterval(25, 25);
      selectedId.set(shown.selectedForTest().id());
      shown.scrollForTest().getViewport().setViewPosition(new java.awt.Point(0, 400));
      scrollY.set(shown.scrollForTest().getViewport().getViewPosition().y);
    });
    assertThat(scrollY.get()).isEqualTo(400);

    // A notification arrives from the background cycle.
    dao.create(
        new Notification(
            0, userId, "INFO", "Nouvelle", LocalDateTime.now(), false, null, null, "IN_APP"));
    EventQueue.invokeAndWait(() -> panel.get().reloadList());
    awaitReported(reported, 42);

    EventQueue.invokeAndWait(() -> {
      NotificationsPanel shown = panel.get();
      layout(shown);
      assertThat(shown.tableForTest().getRowCount()).isEqualTo(42);
      assertThat(shown.selectedForTest()).isNotNull();
      assertThat(shown.selectedForTest().id()).isEqualTo(selectedId.get());
      assertThat(shown.scrollForTest().getViewport().getViewPosition().y).isEqualTo(400);
    });
  }

  private static void layout(Container container) {
    container.doLayout();
    for (Component child : container.getComponents()) {
      if (child instanceof Container nested) layout(nested);
    }
  }

  private static Notification notification(long userId, boolean read) {
    return new Notification(
        0, userId, "INFO", "Rappel", LocalDateTime.now(), read, null, null, "IN_APP");
  }

  private static void awaitReported(AtomicInteger reported, int expected) throws Exception {
    long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
    while (reported.get() != expected && System.nanoTime() < deadline) {
      EventQueue.invokeAndWait(() -> {});
      Thread.sleep(20);
    }
    assertThat(reported.get()).isEqualTo(expected);
  }

  private static JButton findButton(Container root, String text) {
    for (Component child : root.getComponents()) {
      if (child instanceof JButton button && text.equals(button.getText())) return button;
      if (child instanceof Container container) {
        JButton found = findButton(container, text);
        if (found != null) return found;
      }
    }
    return null;
  }
}
