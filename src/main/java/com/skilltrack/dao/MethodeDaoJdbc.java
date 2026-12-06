package com.skilltrack.dao;

import com.skilltrack.config.ConnectionProvider;
import com.skilltrack.model.Methode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class MethodeDaoJdbc implements MethodeDao {
  private final JdbcConnectionAccess connections;

  public MethodeDaoJdbc(Connection connection) {
    this.connections = new JdbcConnectionAccess(connection);
  }

  public MethodeDaoJdbc(ConnectionProvider connectionProvider) {
    this.connections = new JdbcConnectionAccess(connectionProvider);
  }

  @Override
  public Methode create(long userId, Methode methode) {
    return connections.write(
        "Unable to create method",
        connection -> {
          LocalDateTime updatedAt = LocalDateTime.now();
          String sql =
              "INSERT INTO methode(defi_id,demarche_id,nom,description,snippet,sources,validee,"
                  + "date_creation,date_maj) "
                  + "SELECT d.id,?,?,?,?,?,?,?,? FROM defi d WHERE d.id=? AND d.user_id=?";
          try (PreparedStatement statement =
              connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            int index = 1;
            if (methode.demarcheId().isPresent())
              statement.setLong(index++, methode.demarcheId().get());
            else statement.setNull(index++, Types.INTEGER);
            statement.setString(index++, methode.nom());
            statement.setString(index++, methode.description());
            statement.setString(index++, methode.snippet());
            statement.setString(index++, methode.sources());
            statement.setInt(index++, methode.validee() ? 1 : 0);
            statement.setString(index++, methode.dateCreation().toString());
            statement.setString(index++, updatedAt.toString());
            statement.setLong(index++, methode.defiId());
            statement.setLong(index, userId);
            if (statement.executeUpdate() != 1)
              throw new SQLException("Challenge does not exist for profile");
            try (ResultSet keys = statement.getGeneratedKeys()) {
              if (!keys.next()) throw new SQLException("Generated key missing");
              return new Methode(
                  keys.getLong(1),
                  methode.defiId(),
                  methode.demarcheId(),
                  methode.nom(),
                  methode.description(),
                  methode.snippet(),
                  methode.sources(),
                  methode.validee(),
                  methode.dateCreation(),
                  updatedAt);
            }
          }
        });
  }

  @Override
  public List<Methode> findAllForUser(long userId) {
    return connections.read(
        "Unable to read methods",
        connection -> {
          String sql =
              "SELECT m.* FROM methode m JOIN defi d ON d.id=m.defi_id "
                  + "WHERE d.user_id=? ORDER BY m.date_maj DESC,m.id DESC";
          try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
              List<Methode> values = new ArrayList<>();
              while (result.next()) values.add(map(result));
              return values;
            }
          }
        });
  }

  @Override
  public Optional<Methode> findById(long userId, long id) {
    return connections.read(
        "Unable to read method",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT m.* FROM methode m JOIN defi d ON d.id=m.defi_id "
                      + "WHERE d.user_id=? AND m.id=?")) {
            statement.setLong(1, userId);
            statement.setLong(2, id);
            try (ResultSet result = statement.executeQuery()) {
              return result.next() ? Optional.of(map(result)) : Optional.empty();
            }
          }
        });
  }

  @Override
  public Methode update(long userId, Methode methode) {
    return connections.write(
        "Unable to update method",
        connection -> {
          LocalDateTime updatedAt = LocalDateTime.now();
          String sql =
              "UPDATE methode SET defi_id=?,demarche_id=?,nom=?,description=?,snippet=?,sources=?,"
                  + "validee=?,date_maj=? WHERE id=? "
                  + "AND EXISTS (SELECT 1 FROM defi old WHERE old.id=methode.defi_id AND old.user_id=?) "
                  + "AND EXISTS (SELECT 1 FROM defi target WHERE target.id=? AND target.user_id=?)";
          try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, methode, updatedAt);
            statement.setLong(10, userId);
            statement.setLong(11, methode.defiId());
            statement.setLong(12, userId);
            if (statement.executeUpdate() != 1) throw new SQLException("Method does not exist");
            return new Methode(
                methode.id(),
                methode.defiId(),
                methode.demarcheId(),
                methode.nom(),
                methode.description(),
                methode.snippet(),
                methode.sources(),
                methode.validee(),
                methode.dateCreation(),
                updatedAt);
          }
        });
  }

  @Override
  public boolean delete(long userId, long id) {
    return connections.write(
        "Unable to delete method",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "DELETE FROM methode WHERE id=? "
                      + "AND EXISTS (SELECT 1 FROM defi WHERE defi.id=methode.defi_id "
                      + "AND defi.user_id=?)")) {
            statement.setLong(1, id);
            statement.setLong(2, userId);
            return statement.executeUpdate() == 1;
          }
        });
  }

  private void bind(PreparedStatement statement, Methode methode, LocalDateTime updatedAt)
      throws SQLException {
    int index = 1;
    statement.setLong(index++, methode.defiId());
    if (methode.demarcheId().isPresent()) statement.setLong(index++, methode.demarcheId().get());
    else statement.setNull(index++, Types.INTEGER);
    statement.setString(index++, methode.nom());
    statement.setString(index++, methode.description());
    statement.setString(index++, methode.snippet());
    statement.setString(index++, methode.sources());
    statement.setInt(index++, methode.validee() ? 1 : 0);
    statement.setString(index++, updatedAt.toString());
    statement.setLong(index, methode.id());
  }

  private Methode map(ResultSet result) throws SQLException {
    Object rawDemarcheId = result.getObject("demarche_id");
    Long demarcheId = rawDemarcheId == null ? null : ((Number) rawDemarcheId).longValue();
    return new Methode(
        result.getLong("id"),
        result.getLong("defi_id"),
        Optional.ofNullable(demarcheId),
        result.getString("nom"),
        result.getString("description"),
        result.getString("snippet"),
        result.getString("sources"),
        result.getInt("validee") != 0,
        LocalDateTime.parse(result.getString("date_creation").replace(' ', 'T')),
        LocalDateTime.parse(result.getString("date_maj").replace(' ', 'T')));
  }
}
