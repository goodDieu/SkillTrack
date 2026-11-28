package com.skilltrack.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.config.DatabaseManager;
import com.skilltrack.model.Defi;
import com.skilltrack.model.Demarche;
import com.skilltrack.model.DemarcheResultat;
import com.skilltrack.model.Methode;
import com.skilltrack.model.Notification;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShortLivedDaoConnectionsTest {
  @TempDir Path tempDirectory;

  @Test
  void independentDaoConnectionsSerializeConcurrentWrites() throws Exception {
    try (DatabaseManager manager =
        DatabaseManager.forPath(tempDirectory.resolve("concurrent.db"))) {
      manager.initialize();
      var provider = (com.skilltrack.config.ConnectionProvider) manager::openConnection;
      DefiDaoJdbc defiDao = new DefiDaoJdbc(provider);
      NotificationDaoJdbc notificationDao = new NotificationDaoJdbc(provider);
      CountDownLatch start = new CountDownLatch(1);
      List<Future<?>> writes = new ArrayList<>();

      try (ExecutorService executor = Executors.newFixedThreadPool(4)) {
        for (int worker = 0; worker < 4; worker++) {
          int workerId = worker;
          writes.add(
              executor.submit(() -> {
                try {
                  start.await();
                } catch (InterruptedException exception) {
                  Thread.currentThread().interrupt();
                  throw new IllegalStateException("Concurrent test interrupted", exception);
                }
                for (int item = 0; item < 5; item++) {
                  defiDao.create(
                      Defi.builder()
                          .userId(1)
                          .titre("Challenge " + workerId + "-" + item)
                          .difficulte(1)
                          .build());
                  notificationDao.create(
                      new Notification(
                          0,
                          1,
                          "TEST",
                          "Notification " + workerId + "-" + item,
                          LocalDateTime.now(),
                          false,
                          null,
                          null,
                          "IN_APP"));
                }
              }));
        }
        start.countDown();
        for (Future<?> write : writes) write.get(30, TimeUnit.SECONDS);
      }

      assertThat(defiDao.findAllForUser(1)).hasSize(20);
      assertThat(notificationDao.findAllForUser(1)).hasSize(20);
    }
  }

  @Test
  void challengeStepsMethodsAndNotificationsCloseEachProviderConnection() throws Exception {
    try (DatabaseManager manager =
        DatabaseManager.forPath(tempDirectory.resolve("skilltrack.db"))) {
      manager.initialize();
      AtomicInteger openedCount = new AtomicInteger();
      AtomicReference<Connection> lastConnection = new AtomicReference<>();
      var provider =
          (com.skilltrack.config.ConnectionProvider)
              () -> {
                Connection connection = manager.openConnection();
                openedCount.incrementAndGet();
                lastConnection.set(connection);
                return connection;
              };

      Defi challenge =
          new DefiDaoJdbc(provider)
              .create(Defi.builder().userId(1).titre("Challenge").difficulte(1).build());
      assertClosed(lastConnection);

      DemarcheDaoJdbc demarcheDao = new DemarcheDaoJdbc(provider);
      LocalDateTime now = LocalDateTime.now();
      Demarche step =
          demarcheDao.create(
              1,
              new Demarche(
                  0, challenge.id(), "Premier essai", now, DemarcheResultat.PARTIEL, "", null));
      assertClosed(lastConnection);
      assertThat(demarcheDao.findByDefiId(1, challenge.id())).containsExactly(step);
      assertClosed(lastConnection);

      MethodeDaoJdbc methodeDao = new MethodeDaoJdbc(provider);
      Methode method =
          methodeDao.create(
              1,
              new Methode(
                  0,
                  challenge.id(),
                  Optional.of(step.id()),
                  "Approche",
                  "",
                  "",
                  "",
                  false,
                  now,
                  now));
      assertClosed(lastConnection);
      assertThat(methodeDao.findById(1, method.id()))
          .get()
          .satisfies(persisted -> {
            assertThat(persisted.nom()).isEqualTo(method.nom());
            assertThat(persisted.demarcheId()).contains(step.id());
          });
      assertClosed(lastConnection);
      assertThat(methodeDao.delete(1, method.id())).isTrue();
      assertClosed(lastConnection);

      NotificationDaoJdbc notificationDao = new NotificationDaoJdbc(provider);
      Notification recap =
          new Notification(0, 1, "RECAP_HEBDO", "Résumé", now, false, "SEMAINE", 20_000L, "IN_APP");
      assertThat(notificationDao.createWeeklyRecapIfAbsent(recap)).isPresent();
      assertClosed(lastConnection);
      assertThat(notificationDao.createWeeklyRecapIfAbsent(recap)).isEmpty();
      assertClosed(lastConnection);
      assertThat(notificationDao.findAllForUser(1)).hasSize(1);
      assertClosed(lastConnection);

      assertThat(openedCount).hasValue(9);
    }
  }

  private void assertClosed(AtomicReference<Connection> lastConnection) throws Exception {
    assertThat(lastConnection.get().isClosed()).isTrue();
  }
}
