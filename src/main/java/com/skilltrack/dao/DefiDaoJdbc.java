package com.skilltrack.dao;

import com.skilltrack.config.ConnectionProvider;
import com.skilltrack.model.Defi;
import com.skilltrack.model.DefiStatut;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class DefiDaoJdbc implements DefiDao {
  private final Connection connection;
  private final ConnectionProvider connectionProvider;

  public DefiDaoJdbc(Connection connection) {
    this.connection = Objects.requireNonNull(connection);
    this.connectionProvider = null;
  }

  public DefiDaoJdbc(ConnectionProvider connectionProvider) {
    this.connection = null;
    this.connectionProvider = Objects.requireNonNull(connectionProvider);
  }

  @Override
  public Defi create(Defi entity) {
    return withConnection(
        "Unable to create challenge",
        true,
        connection -> {
          String sql =
              "INSERT INTO defi(user_id,objectif_id,titre,description,categorie,motif_abandon,statut,"
                  + "difficulte,date_creation,date_resolution,date_maj) VALUES(?,?,?,?,?,?,?,?,?,?,?)";
          try (PreparedStatement statement =
              connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, entity.userId());
            if (entity.objectifId().isPresent()) statement.setLong(2, entity.objectifId().get());
            else statement.setNull(2, Types.INTEGER);
            statement.setString(3, entity.titre());
            statement.setString(4, entity.description());
            statement.setString(5, entity.categorie());
            statement.setString(6, entity.motifAbandon());
            statement.setString(7, entity.statut().name());
            statement.setInt(8, entity.difficulte());
            statement.setString(9, entity.dateCreation().toString());
            if (entity.dateResolution().isPresent())
              statement.setString(10, entity.dateResolution().get().toString());
            else statement.setNull(10, Types.VARCHAR);
            statement.setString(11, entity.dateMaj().toString());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
              if (!keys.next()) throw new SQLException("Generated key missing");
              return entity.withId(keys.getLong(1));
            }
          }
        });
  }

  @Override
  public Optional<Defi> findById(long userId, long id) {
    return withConnection(
        "Unable to read challenge",
        false,
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement("SELECT * FROM defi WHERE user_id=? AND id=?")) {
            statement.setLong(1, userId);
            statement.setLong(2, id);
            try (ResultSet result = statement.executeQuery()) {
              return result.next() ? Optional.of(map(result)) : Optional.empty();
            }
          }
        });
  }

  @Override
  public List<Defi> findAllForUser(long userId) {
    return search(userId, null, null, null, null, null, null);
  }

  @Override
  public Defi update(Defi entity) {
    return withConnection(
        "Unable to update challenge",
        true,
        connection -> {
          LocalDateTime updatedAt = LocalDateTime.now();
          String sql =
              "UPDATE defi SET objectif_id=?,titre=?,description=?,categorie=?,motif_abandon=?,"
                  + "statut=?,difficulte=?,date_resolution=?,date_maj=? WHERE id=? AND user_id=?";
          try (PreparedStatement statement = connection.prepareStatement(sql)) {
            if (entity.objectifId().isPresent()) statement.setLong(1, entity.objectifId().get());
            else statement.setNull(1, Types.INTEGER);
            statement.setString(2, entity.titre());
            statement.setString(3, entity.description());
            statement.setString(4, entity.categorie());
            statement.setString(5, entity.motifAbandon());
            statement.setString(6, entity.statut().name());
            statement.setInt(7, entity.difficulte());
            if (entity.dateResolution().isPresent())
              statement.setString(8, entity.dateResolution().get().toString());
            else statement.setNull(8, Types.VARCHAR);
            statement.setString(9, updatedAt.toString());
            statement.setLong(10, entity.id());
            statement.setLong(11, entity.userId());
            if (statement.executeUpdate() != 1) throw new SQLException("Challenge does not exist");
            return new Defi(
                entity.id(),
                entity.userId(),
                entity.objectifId(),
                entity.titre(),
                entity.description(),
                entity.categorie(),
                entity.motifAbandon(),
                entity.statut(),
                entity.difficulte(),
                entity.dateCreation(),
                entity.dateResolution(),
                updatedAt);
          }
        });
  }

  @Override
  public boolean delete(long userId, long id) {
    return withConnection(
        "Unable to delete challenge",
        true,
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement("DELETE FROM defi WHERE id=? AND user_id=?")) {
            statement.setLong(1, id);
            statement.setLong(2, userId);
            return statement.executeUpdate() == 1;
          }
        });
  }

  @Override
  public List<Defi> search(
      long userId,
      DefiStatut statut,
      String tag,
      Long objectifId,
      LocalDate from,
      LocalDate to,
      Integer difficulty) {
    return withConnection(
        "Unable to search challenges",
        false,
        connection -> {
          StringBuilder sql = new StringBuilder("SELECT DISTINCT d.* FROM defi d");
          List<Object> parameters = new ArrayList<>();
          if (tag != null && !tag.isBlank()) {
            sql.append(" JOIN defi_tag dt ON dt.defi_id=d.id JOIN tag t ON t.id=dt.tag_id");
          }
          sql.append(" WHERE d.user_id=?");
          parameters.add(userId);
          if (statut != null) {
            sql.append(" AND d.statut=?");
            parameters.add(statut.name());
          }
          if (tag != null && !tag.isBlank()) {
            sql.append(" AND t.libelle=?");
            parameters.add(tag);
          }
          if (objectifId != null) {
            sql.append(" AND d.objectif_id=?");
            parameters.add(objectifId);
          }
          if (from != null) {
            sql.append(" AND date(d.date_creation)>=?");
            parameters.add(from.toString());
          }
          if (to != null) {
            sql.append(" AND date(d.date_creation)<=?");
            parameters.add(to.toString());
          }
          if (difficulty != null) {
            sql.append(" AND d.difficulte=?");
            parameters.add(difficulty);
          }
          sql.append(" ORDER BY d.date_maj DESC");
          try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < parameters.size(); i++)
              statement.setObject(i + 1, parameters.get(i));
            try (ResultSet result = statement.executeQuery()) {
              List<Defi> values = new ArrayList<>();
              while (result.next()) values.add(map(result));
              return values;
            }
          }
        });
  }

  @Override
  public boolean hasSuccessfulDemarche(long userId, long defiId) {
    return withConnection(
        "Unable to verify challenge resolution",
        false,
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT 1 FROM demarche step JOIN defi challenge ON challenge.id=step.defi_id "
                      + "WHERE challenge.user_id=? AND challenge.id=? "
                      + "AND step.resultat='SUCCÈS' LIMIT 1")) {
            statement.setLong(1, userId);
            statement.setLong(2, defiId);
            try (ResultSet result = statement.executeQuery()) {
              return result.next();
            }
          }
        });
  }

  @Override
  public Set<Long> findFocusedIds(long userId) {
    return withConnection(
        "Unable to read focused challenges",
        false,
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT id FROM defi WHERE user_id=? AND prioritaire=1 ORDER BY date_maj DESC")) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
              Set<Long> ids = new LinkedHashSet<>();
              while (result.next()) ids.add(result.getLong(1));
              return ids;
            }
          }
        });
  }

  @Override
  public int countActiveFocused(long userId) {
    return withConnection(
        "Unable to count active focused challenges",
        false,
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT COUNT(*) FROM defi WHERE user_id=? AND prioritaire=1 "
                      + "AND statut IN ('OUVERT','EN_COURS')")) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
              return result.next() ? result.getInt(1) : 0;
            }
          }
        });
  }

  @Override
  public void setFocused(long userId, long defiId, boolean focused) {
    withConnection(
        "Unable to update challenge focus",
        true,
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "UPDATE defi SET prioritaire=?, date_maj=? WHERE id=? AND user_id=?")) {
            statement.setInt(1, focused ? 1 : 0);
            statement.setString(2, LocalDateTime.now().toString());
            statement.setLong(3, defiId);
            statement.setLong(4, userId);
            statement.executeUpdate();
            return null;
          }
        });
  }

  private Defi map(ResultSet result) throws SQLException {
    Object rawObjectifId = result.getObject("objectif_id");
    Long objectifId = rawObjectifId == null ? null : ((Number) rawObjectifId).longValue();
    String resolution = result.getString("date_resolution");
    return Defi.builder()
        .id(result.getLong("id"))
        .userId(result.getLong("user_id"))
        .objectifId(objectifId)
        .titre(result.getString("titre"))
        .description(result.getString("description"))
        .categorie(result.getString("categorie"))
        .motifAbandon(result.getString("motif_abandon"))
        .statut(DefiStatut.valueOf(result.getString("statut")))
        .difficulte(result.getInt("difficulte"))
        .dateCreation(LocalDateTime.parse(result.getString("date_creation").replace(' ', 'T')))
        .dateResolution(
            resolution == null ? null : LocalDateTime.parse(resolution.replace(' ', 'T')))
        .dateMaj(LocalDateTime.parse(result.getString("date_maj").replace(' ', 'T')))
        .build();
  }

  private <T> T withConnection(String errorMessage, boolean write, SqlOperation<T> operation) {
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
      if (!connection.getAutoCommit()) connection.rollback();
    } catch (SQLException rollbackException) {
      exception.addSuppressed(rollbackException);
    }
  }

  @FunctionalInterface
  private interface SqlOperation<T> {
    T apply(Connection connection) throws SQLException;
  }
}
