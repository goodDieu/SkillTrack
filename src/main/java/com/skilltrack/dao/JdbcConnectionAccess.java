package com.skilltrack.dao;

import com.skilltrack.config.ConnectionProvider;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

final class JdbcConnectionAccess {
  private final Connection connection;
  private final ConnectionProvider connectionProvider;

  JdbcConnectionAccess(Connection connection) {
    this.connection = Objects.requireNonNull(connection);
    this.connectionProvider = null;
  }

  JdbcConnectionAccess(ConnectionProvider connectionProvider) {
    this.connection = null;
    this.connectionProvider = Objects.requireNonNull(connectionProvider);
  }

  <T> T read(String errorMessage, SqlOperation<T> operation) {
    return execute(errorMessage, false, operation);
  }

  <T> T write(String errorMessage, SqlOperation<T> operation) {
    return execute(errorMessage, true, operation);
  }

  <T> T transaction(String errorMessage, SqlOperation<T> operation) {
    if (connection == null) return execute(errorMessage, true, operation);

    boolean restoreAutoCommit = false;
    RuntimeException failure = null;
    try {
      restoreAutoCommit = connection.getAutoCommit();
      if (restoreAutoCommit) connection.setAutoCommit(false);
      T result = operation.apply(connection);
      connection.commit();
      return result;
    } catch (SQLException exception) {
      rollback(connection, true, true, exception);
      failure = new DaoException(errorMessage, exception);
      throw failure;
    } catch (RuntimeException exception) {
      rollback(connection, true, true, exception);
      failure = exception;
      throw exception;
    } finally {
      if (restoreAutoCommit) {
        try {
          connection.setAutoCommit(true);
        } catch (SQLException exception) {
          if (failure != null) failure.addSuppressed(exception);
          else throw new DaoException("Unable to restore database transaction mode", exception);
        }
      }
    }
  }

  private <T> T execute(String errorMessage, boolean write, SqlOperation<T> operation) {
    if (connection != null) return execute(connection, errorMessage, write, operation, false);
    try (Connection opened = connectionProvider.openConnection()) {
      return execute(opened, errorMessage, write, operation, true);
    } catch (SQLException exception) {
      throw new DaoException(errorMessage, exception);
    }
  }

  private <T> T execute(
      Connection connection,
      String errorMessage,
      boolean write,
      SqlOperation<T> operation,
      boolean rollbackOnFailure) {
    try {
      T result = operation.apply(connection);
      if (write && !connection.getAutoCommit()) connection.commit();
      return result;
    } catch (SQLException exception) {
      rollback(connection, write, rollbackOnFailure, exception);
      throw new DaoException(errorMessage, exception);
    } catch (RuntimeException exception) {
      rollback(connection, write, rollbackOnFailure, exception);
      throw exception;
    }
  }

  private void rollback(
      Connection connection, boolean write, boolean rollbackOnFailure, Exception exception) {
    if (!rollbackOnFailure || !write) return;
    try {
      connection.rollback();
    } catch (SQLException rollbackException) {
      exception.addSuppressed(rollbackException);
    }
  }

  @FunctionalInterface
  interface SqlOperation<T> {
    T apply(Connection connection) throws SQLException;
  }
}
