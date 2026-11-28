package com.skilltrack.dao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skilltrack.config.DatabaseManager;
import com.skilltrack.model.Defi;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DefiDaoJdbcTest {
  @TempDir Path tempDirectory;

  @Test
  void providerBackedChallengeOperationsUseShortLivedConnectionsAndRollbackFailures()
      throws Exception {
    try (DatabaseManager manager =
        DatabaseManager.forPath(tempDirectory.resolve("skilltrack.db"))) {
      manager.initialize();
      AtomicInteger openedCount = new AtomicInteger();
      AtomicReference<Connection> lastConnection = new AtomicReference<>();
      DefiDaoJdbc dao =
          new DefiDaoJdbc(() -> {
            Connection connection = manager.openConnection();
            openedCount.incrementAndGet();
            lastConnection.set(connection);
            return connection;
          });

      Defi created = dao.create(Defi.builder().userId(1).titre("First").difficulte(1).build());
      assertThat(openedCount).hasValue(1);
      assertThat(lastConnection.get().isClosed()).isTrue();
      assertThat(dao.findById(1, created.id())).contains(created);
      assertThat(openedCount).hasValue(2);
      assertThat(lastConnection.get().isClosed()).isTrue();

      assertThatThrownBy(
              () -> dao.create(Defi.builder().userId(1).titre("Invalid").difficulte(6).build()))
          .isInstanceOf(DaoException.class);
      assertThat(lastConnection.get().isClosed()).isTrue();
      assertThat(dao.findAllForUser(1)).containsExactly(created);
      assertThat(openedCount).hasValue(4);
      assertThat(lastConnection.get().isClosed()).isTrue();

      assertThat(dao.delete(1, created.id())).isTrue();
      assertThat(lastConnection.get().isClosed()).isTrue();
      assertThat(dao.findAllForUser(1)).isEmpty();
      assertThat(openedCount).hasValue(6);
      assertThat(lastConnection.get().isClosed()).isTrue();
    }
  }
}
