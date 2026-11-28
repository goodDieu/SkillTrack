package com.skilltrack.dao;

import com.skilltrack.config.ConnectionProvider;
import com.skilltrack.model.Utilisateur;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

public final class UtilisateurDaoJdbc implements UtilisateurDao {
  private final Connection connection;
  private final ConnectionProvider connectionProvider;

  public UtilisateurDaoJdbc(Connection connection) {
    this.connection = Objects.requireNonNull(connection);
    this.connectionProvider = null;
  }

  public UtilisateurDaoJdbc(ConnectionProvider connectionProvider) {
    this.connection = null;
    this.connectionProvider = Objects.requireNonNull(connectionProvider);
  }

  @Override
  public Optional<Utilisateur> findActive() {
    try {
      return withConnection(connection -> findActive(connection));
    } catch (SQLException exception) {
      throw new DaoException("Unable to read local profile", exception);
    }
  }

  @Override
  public Utilisateur save(Utilisateur utilisateur) {
    try {
      return withConnection(connection -> save(connection, utilisateur));
    } catch (SQLException exception) {
      throw new DaoException("Unable to save local profile", exception);
    }
  }

  private Utilisateur save(Connection connection, Utilisateur utilisateur) throws SQLException {
    boolean restoreAutoCommit = connection.getAutoCommit();
    if (restoreAutoCommit) connection.setAutoCommit(false);
    SQLException failure = null;
    try {
      Optional<Utilisateur> active = findActive(connection);
      Utilisateur saved;
      if (active.isPresent()) {
        String sql =
            "UPDATE utilisateur SET nom=?, email=?, objectif_carriere=?, preferences_json=? "
                + "WHERE id=?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
          statement.setString(1, utilisateur.nom());
          statement.setString(2, utilisateur.email());
          statement.setString(3, utilisateur.objectifCarriere());
          statement.setString(4, utilisateur.preferencesJson());
          statement.setLong(5, active.get().id());
          if (statement.executeUpdate() != 1) throw new SQLException("Profile does not exist");
          saved =
              new Utilisateur(
                  active.get().id(),
                  utilisateur.nom(),
                  utilisateur.email(),
                  utilisateur.objectifCarriere(),
                  active.get().dateCreation(),
                  utilisateur.preferencesJson());
        }
      } else {
        String sql =
            "INSERT INTO utilisateur(nom,email,objectif_carriere,date_creation,preferences_json) "
                + "VALUES(?,?,?,?,?)";
        try (PreparedStatement statement =
            connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
          statement.setString(1, utilisateur.nom());
          statement.setString(2, utilisateur.email());
          statement.setString(3, utilisateur.objectifCarriere());
          statement.setString(4, utilisateur.dateCreation().toString());
          statement.setString(5, utilisateur.preferencesJson());
          statement.executeUpdate();
          try (ResultSet keys = statement.getGeneratedKeys()) {
            if (!keys.next()) throw new SQLException("Generated profile key missing");
            saved =
                new Utilisateur(
                    keys.getLong(1),
                    utilisateur.nom(),
                    utilisateur.email(),
                    utilisateur.objectifCarriere(),
                    utilisateur.dateCreation(),
                    utilisateur.preferencesJson());
          }
        }
      }

      connection.commit();
      return saved;
    } catch (SQLException exception) {
      failure = exception;
      try {
        connection.rollback();
      } catch (SQLException rollbackException) {
        exception.addSuppressed(rollbackException);
      }
      throw exception;
    } finally {
      if (restoreAutoCommit) {
        try {
          connection.setAutoCommit(true);
        } catch (SQLException restoreException) {
          if (failure != null) failure.addSuppressed(restoreException);
          else throw restoreException;
        }
      }
    }
  }

  private Optional<Utilisateur> findActive(Connection connection) throws SQLException {
    String sql = "SELECT * FROM utilisateur ORDER BY id LIMIT 1";
    try (Statement statement = connection.createStatement();
        ResultSet result = statement.executeQuery(sql)) {
      return result.next() ? Optional.of(map(result)) : Optional.empty();
    }
  }

  private <T> T withConnection(SqlOperation<T> operation) throws SQLException {
    if (connection != null) return operation.apply(connection);
    try (Connection opened = connectionProvider.openConnection()) {
      return operation.apply(opened);
    }
  }

  private Utilisateur map(ResultSet result) throws SQLException {
    String creation = result.getString("date_creation");
    return new Utilisateur(
        result.getLong("id"),
        result.getString("nom"),
        result.getString("email"),
        result.getString("objectif_carriere"),
        LocalDateTime.parse(creation.replace(' ', 'T')),
        result.getString("preferences_json"));
  }

  @FunctionalInterface
  private interface SqlOperation<T> {
    T apply(Connection connection) throws SQLException;
  }
}
