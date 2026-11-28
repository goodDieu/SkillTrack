package com.skilltrack.dao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skilltrack.config.DatabaseManager;
import com.skilltrack.model.Utilisateur;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UtilisateurDaoJdbcTest {
  @TempDir Path tempDirectory;

  @Test
  void providerBackedProfileOperationsUseAndCloseShortLivedConnections() throws Exception {
    try (DatabaseManager manager =
        DatabaseManager.forPath(tempDirectory.resolve("skilltrack.db"))) {
      manager.initialize();
      AtomicInteger openedCount = new AtomicInteger();
      AtomicReference<Connection> lastConnection = new AtomicReference<>();
      UtilisateurDaoJdbc dao =
          new UtilisateurDaoJdbc(() -> {
            Connection connection = manager.openConnection();
            openedCount.incrementAndGet();
            lastConnection.set(connection);
            return connection;
          });

      assertThat(dao.findActive()).isPresent();
      assertThat(openedCount).hasValue(1);
      assertThat(lastConnection.get().isClosed()).isTrue();

      Utilisateur updated =
          dao.save(
              new Utilisateur(
                  0,
                  "Ada Lovelace",
                  "ada@example.com",
                  "Mathématiques",
                  LocalDateTime.now(),
                  "{}"));
      assertThat(openedCount).hasValue(2);
      assertThat(lastConnection.get().isClosed()).isTrue();

      assertThat(dao.findActive()).contains(updated);
      assertThat(openedCount).hasValue(3);
      assertThat(lastConnection.get().isClosed()).isTrue();

      assertThatThrownBy(() ->
              dao.save(
                  new Utilisateur(
                      updated.id(),
                      null,
                      "ada@example.com",
                      "Mathématiques",
                      updated.dateCreation(),
                      "{}")))
          .isInstanceOf(DaoException.class);
      assertThat(lastConnection.get().isClosed()).isTrue();
      assertThat(dao.findActive()).contains(updated);
      assertThat(openedCount).hasValue(5);
      assertThat(lastConnection.get().isClosed()).isTrue();
    }
  }
}
