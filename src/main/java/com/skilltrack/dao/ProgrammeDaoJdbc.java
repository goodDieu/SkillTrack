package com.skilltrack.dao;

import com.skilltrack.config.ConnectionProvider;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.Programme;
import com.skilltrack.model.ProgrammeSession;
import com.skilltrack.model.ProgrammeType;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ProgrammeDaoJdbc implements ProgrammeDao {
  private final JdbcConnectionAccess connections;

  public ProgrammeDaoJdbc(Connection connection) {
    this.connections = new JdbcConnectionAccess(connection);
  }

  public ProgrammeDaoJdbc(ConnectionProvider connectionProvider) {
    this.connections = new JdbcConnectionAccess(connectionProvider);
  }

  @Override
  public Programme create(Programme programme, Objectif objectif, List<String> milestoneLabels) {
    return connections.transaction(
        "Unable to create programme",
        connection -> {
          LocalDateTime now = LocalDateTime.now();
          long objectifId = insertObjectif(connection, objectif, now);
          insertMilestones(connection, objectifId, milestoneLabels);
          String sql =
              "INSERT INTO programme(user_id,objectif_id,type,pack_id,date_debut,duree_jours,"
                  + "date_maj) VALUES(?,?,?,?,?,?,?)";
          try (PreparedStatement statement =
              connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, programme.userId());
            statement.setLong(2, objectifId);
            statement.setString(3, programme.type().name());
            statement.setString(4, programme.packId());
            statement.setString(5, programme.dateDebut().toString());
            statement.setInt(6, programme.dureeJours());
            statement.setString(7, now.toString());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
              if (!keys.next()) throw new SQLException("Generated key missing");
              return new Programme(
                  keys.getLong(1),
                  programme.userId(),
                  objectifId,
                  programme.type(),
                  programme.packId(),
                  programme.dateDebut(),
                  programme.dureeJours(),
                  now);
            }
          }
        });
  }

  private long insertObjectif(Connection connection, Objectif objectif, LocalDateTime now)
      throws SQLException {
    String sql =
        "INSERT INTO objectif(user_id,titre,description,type,date_debut,date_cible,statut,"
            + "priorite,motif_abandon,date_creation,date_maj) VALUES(?,?,?,?,?,?,?,?,?,?,?)";
    try (PreparedStatement statement =
        connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
      statement.setLong(1, objectif.userId());
      statement.setString(2, objectif.titre());
      statement.setString(3, objectif.description());
      statement.setString(4, objectif.type().name());
      statement.setString(5, objectif.dateDebut().toString());
      statement.setString(6, objectif.dateCible().toString());
      statement.setString(7, objectif.statut().name());
      statement.setInt(8, objectif.priorite());
      statement.setNull(9, Types.VARCHAR);
      statement.setString(10, objectif.dateCreation().toString());
      statement.setString(11, now.toString());
      statement.executeUpdate();
      try (ResultSet keys = statement.getGeneratedKeys()) {
        if (!keys.next()) throw new SQLException("Generated key missing");
        return keys.getLong(1);
      }
    }
  }

  private void insertMilestones(Connection connection, long objectifId, List<String> labels)
      throws SQLException {
    try (PreparedStatement statement =
        connection.prepareStatement(
            "INSERT INTO jalon(objectif_id,libelle,fait,ordre) VALUES(?,?,0,?)")) {
      int order = 1;
      for (String label : labels) {
        statement.setLong(1, objectifId);
        statement.setString(2, label);
        statement.setInt(3, order++);
        statement.addBatch();
      }
      statement.executeBatch();
    }
  }

  @Override
  public List<Programme> findAllForUser(long userId) {
    return connections.read(
        "Unable to read programmes",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT * FROM programme WHERE user_id=? ORDER BY date_debut DESC, id DESC")) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
              List<Programme> values = new ArrayList<>();
              while (result.next()) values.add(map(result));
              return values;
            }
          }
        });
  }

  @Override
  public Optional<Programme> find(long userId, long programmeId) {
    return connections.read(
        "Unable to read programme",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement("SELECT * FROM programme WHERE user_id=? AND id=?")) {
            statement.setLong(1, userId);
            statement.setLong(2, programmeId);
            try (ResultSet result = statement.executeQuery()) {
              return result.next() ? Optional.of(map(result)) : Optional.empty();
            }
          }
        });
  }

  @Override
  public Programme update(Programme programme, Objectif objectif, List<String> milestoneLabels) {
    return connections.transaction(
        "Unable to update programme",
        connection -> {
          LocalDateTime now = LocalDateTime.now();
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "UPDATE programme SET pack_id=?,duree_jours=?,date_maj=? "
                      + "WHERE id=? AND user_id=? AND objectif_id=?")) {
            statement.setString(1, programme.packId());
            statement.setInt(2, programme.dureeJours());
            statement.setString(3, now.toString());
            statement.setLong(4, programme.id());
            statement.setLong(5, programme.userId());
            statement.setLong(6, programme.objectifId());
            if (statement.executeUpdate() != 1)
              throw new SQLException("Programme does not exist for profile");
          }
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "UPDATE objectif SET titre=?,date_cible=?,statut=?,date_maj=? "
                      + "WHERE id=? AND user_id=?")) {
            statement.setString(1, objectif.titre());
            statement.setString(2, objectif.dateCible().toString());
            statement.setString(3, objectif.statut().name());
            statement.setString(4, now.toString());
            statement.setLong(5, objectif.id());
            statement.setLong(6, programme.userId());
            if (statement.executeUpdate() != 1)
              throw new SQLException("Programme objective does not exist for profile");
          }
          execute(
              connection,
              "DELETE FROM programme_session WHERE programme_id=? AND jour>?",
              programme.id(),
              programme.dureeJours());
          execute(
              connection,
              "DELETE FROM jalon WHERE objectif_id=? AND ordre>?",
              programme.objectifId(),
              programme.dureeJours());
          for (int day = 1; day <= milestoneLabels.size(); day++) {
            String label = milestoneLabels.get(day - 1);
            try (PreparedStatement statement =
                connection.prepareStatement(
                    "UPDATE jalon SET libelle=? WHERE objectif_id=? AND ordre=?")) {
              statement.setString(1, label);
              statement.setLong(2, programme.objectifId());
              statement.setInt(3, day);
              if (statement.executeUpdate() == 0) {
                try (PreparedStatement insert =
                    connection.prepareStatement(
                        "INSERT INTO jalon(objectif_id,libelle,fait,ordre) VALUES(?,?,0,?)")) {
                  insert.setLong(1, programme.objectifId());
                  insert.setString(2, label);
                  insert.setInt(3, day);
                  insert.executeUpdate();
                }
              }
            }
          }
          return new Programme(
              programme.id(),
              programme.userId(),
              programme.objectifId(),
              programme.type(),
              programme.packId(),
              programme.dateDebut(),
              programme.dureeJours(),
              now);
        });
  }

  @Override
  public boolean delete(long userId, long programmeId) {
    return connections.transaction(
        "Unable to delete programme",
        connection -> {
          long objectifId;
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT objectif_id FROM programme WHERE id=? AND user_id=?")) {
            statement.setLong(1, programmeId);
            statement.setLong(2, userId);
            try (ResultSet result = statement.executeQuery()) {
              if (!result.next()) return false;
              objectifId = result.getLong(1);
            }
          }
          execute(connection, "DELETE FROM programme_session WHERE programme_id=?", programmeId);
          execute(connection, "DELETE FROM programme WHERE id=?", programmeId);
          execute(connection, "DELETE FROM objectif_competence WHERE objectif_id=?", objectifId);
          execute(connection, "DELETE FROM jalon WHERE objectif_id=?", objectifId);
          execute(connection, "DELETE FROM objectif WHERE id=?", objectifId);
          return true;
        });
  }

  private void execute(Connection connection, String sql, long id) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, id);
      statement.executeUpdate();
    }
  }

  private void execute(Connection connection, String sql, long id, int day) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setLong(1, id);
      statement.setInt(2, day);
      statement.executeUpdate();
    }
  }

  @Override
  public ProgrammeSession addSession(long userId, long programmeId, ProgrammeSession session) {
    return connections.transaction(
        "Unable to record programme session",
        connection -> {
          String sql =
              "INSERT INTO programme_session(programme_id,jour,date,minutes,note) "
                  + "SELECT p.id,?,?,?,? FROM programme p WHERE p.id=? AND p.user_id=?";
          try (PreparedStatement statement =
              connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, session.jour());
            statement.setString(2, session.date().toString());
            statement.setInt(3, session.minutes());
            if (session.note() == null || session.note().isBlank())
              statement.setNull(4, Types.VARCHAR);
            else statement.setString(4, session.note());
            statement.setLong(5, programmeId);
            statement.setLong(6, userId);
            if (statement.executeUpdate() != 1)
              throw new SQLException("Programme does not exist for profile");
            try (ResultSet keys = statement.getGeneratedKeys()) {
              if (!keys.next()) throw new SQLException("Generated key missing");
              return new ProgrammeSession(
                  keys.getLong(1),
                  programmeId,
                  session.jour(),
                  session.date(),
                  session.minutes(),
                  session.note());
            }
          }
        });
  }

  @Override
  public List<ProgrammeSession> findSessions(long userId, long programmeId) {
    return connections.read(
        "Unable to read programme sessions",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT s.* FROM programme_session s JOIN programme p ON p.id=s.programme_id "
                      + "WHERE p.user_id=? AND p.id=? ORDER BY s.date, s.id")) {
            statement.setLong(1, userId);
            statement.setLong(2, programmeId);
            try (ResultSet result = statement.executeQuery()) {
              List<ProgrammeSession> values = new ArrayList<>();
              while (result.next())
                values.add(
                    new ProgrammeSession(
                        result.getLong("id"),
                        result.getLong("programme_id"),
                        result.getInt("jour"),
                        LocalDate.parse(result.getString("date")),
                        result.getInt("minutes"),
                        result.getString("note")));
              return values;
            }
          }
        });
  }

  private Programme map(ResultSet result) throws SQLException {
    return new Programme(
        result.getLong("id"),
        result.getLong("user_id"),
        result.getLong("objectif_id"),
        ProgrammeType.valueOf(result.getString("type")),
        result.getString("pack_id"),
        LocalDate.parse(result.getString("date_debut")),
        result.getInt("duree_jours"),
        LocalDateTime.parse(result.getString("date_maj").replace(' ', 'T')));
  }
}
