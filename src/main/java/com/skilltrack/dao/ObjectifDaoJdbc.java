package com.skilltrack.dao;

import com.skilltrack.config.ConnectionProvider;
import com.skilltrack.model.Jalon;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.model.ObjectifType;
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

public final class ObjectifDaoJdbc implements ObjectifDao {
  private final JdbcConnectionAccess connections;

  public ObjectifDaoJdbc(Connection connection) {
    this.connections = new JdbcConnectionAccess(connection);
  }

  public ObjectifDaoJdbc(ConnectionProvider connectionProvider) {
    this.connections = new JdbcConnectionAccess(connectionProvider);
  }

  @Override
  public Objectif create(Objectif objectif) {
    return connections.write(
        "Unable to create objective",
        connection -> {
          LocalDateTime updatedAt = LocalDateTime.now();
          String sql =
              "INSERT INTO objectif(user_id,titre,description,type,date_debut,date_cible,statut,"
                  + "priorite,motif_abandon,date_creation,date_maj) VALUES(?,?,?,?,?,?,?,?,?,?,?)";
          try (PreparedStatement statement =
              connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, objectif, false, updatedAt);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
              if (!keys.next()) throw new SQLException("Generated key missing");
              return new Objectif(
                  keys.getLong(1),
                  objectif.userId(),
                  objectif.titre(),
                  objectif.description(),
                  objectif.type(),
                  objectif.dateDebut(),
                  objectif.dateCible(),
                  objectif.statut(),
                  objectif.priorite(),
                  objectif.motifAbandon(),
                  objectif.dateCreation(),
                  updatedAt);
            }
          }
        });
  }

  @Override
  public List<Objectif> findAllForUser(long userId) {
    return connections.read(
        "Unable to read objectives",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT * FROM objectif WHERE user_id=? ORDER BY date_cible")) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
              List<Objectif> values = new ArrayList<>();
              while (result.next()) values.add(mapObjectif(result));
              return values;
            }
          }
        });
  }

  @Override
  public Objectif update(Objectif objectif) {
    return connections.transaction(
        "Unable to update objective",
        connection -> {
          LocalDateTime updatedAt = LocalDateTime.now();
          String sql =
              "UPDATE objectif SET titre=?,description=?,type=?,date_debut=?,date_cible=?,statut=?,"
                  + "priorite=?,motif_abandon=?,date_maj=? WHERE id=? AND user_id=?";
          try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, objectif, true, updatedAt);
            statement.setLong(11, objectif.userId());
            if (statement.executeUpdate() != 1) throw new SQLException("Objective does not exist");
          }
          if (objectif.statut() == ObjectifStatut.ATTEINT) {
            try (PreparedStatement statement =
                connection.prepareStatement(
                    "UPDATE jalon SET fait=1,date_fait=? WHERE objectif_id=? AND fait=0")) {
              statement.setString(1, LocalDate.now().toString());
              statement.setLong(2, objectif.id());
              statement.executeUpdate();
            }
          }
          return new Objectif(
              objectif.id(),
              objectif.userId(),
              objectif.titre(),
              objectif.description(),
              objectif.type(),
              objectif.dateDebut(),
              objectif.dateCible(),
              objectif.statut(),
              objectif.priorite(),
              objectif.motifAbandon(),
              objectif.dateCreation(),
              updatedAt);
        });
  }

  @Override
  public boolean delete(long userId, long id) {
    return connections.transaction(
        "Unable to delete objective",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "DELETE FROM objectif_competence WHERE objectif_id=? "
                      + "AND EXISTS (SELECT 1 FROM objectif WHERE id=? AND user_id=?)")) {
            statement.setLong(1, id);
            statement.setLong(2, id);
            statement.setLong(3, userId);
            statement.executeUpdate();
          }
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "DELETE FROM jalon WHERE objectif_id=? "
                      + "AND EXISTS (SELECT 1 FROM objectif WHERE id=? AND user_id=?)")) {
            statement.setLong(1, id);
            statement.setLong(2, id);
            statement.setLong(3, userId);
            statement.executeUpdate();
          }
          try (PreparedStatement statement =
              connection.prepareStatement("DELETE FROM objectif WHERE id=? AND user_id=?")) {
            statement.setLong(1, id);
            statement.setLong(2, userId);
            return statement.executeUpdate() == 1;
          }
        });
  }

  @Override
  public List<Jalon> findMilestones(long userId, long objectifId) {
    return connections.read(
        "Unable to read objective milestones",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT j.* FROM jalon j JOIN objectif o ON o.id=j.objectif_id "
                      + "WHERE o.user_id=? AND o.id=? ORDER BY j.ordre,j.id")) {
            statement.setLong(1, userId);
            statement.setLong(2, objectifId);
            try (ResultSet result = statement.executeQuery()) {
              List<Jalon> values = new ArrayList<>();
              while (result.next()) values.add(mapMilestone(result));
              return values;
            }
          }
        });
  }

  @Override
  public java.util.Map<Long, List<Jalon>> findMilestonesForUser(long userId) {
    return connections.read(
        "Unable to read user objective milestones",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT j.* FROM jalon j JOIN objectif o ON o.id=j.objectif_id "
                      + "WHERE o.user_id=? ORDER BY j.objectif_id,j.ordre,j.id")) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
              java.util.Map<Long, List<Jalon>> grouped = new java.util.LinkedHashMap<>();
              while (result.next()) {
                Jalon milestone = mapMilestone(result);
                grouped
                    .computeIfAbsent(milestone.objectifId(), ignored -> new ArrayList<>())
                    .add(milestone);
              }
              return grouped;
            }
          }
        });
  }

  @Override
  public Jalon addMilestone(long userId, long objectifId, String label) {
    return connections.transaction(
        "Unable to add objective milestone",
        connection -> {
          int nextOrder;
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT COALESCE(MAX(j.ordre),0)+1 FROM jalon j "
                      + "JOIN objectif o ON o.id=j.objectif_id WHERE o.user_id=? AND o.id=?")) {
            statement.setLong(1, userId);
            statement.setLong(2, objectifId);
            try (ResultSet result = statement.executeQuery()) {
              if (!result.next()) throw new SQLException("Unable to determine milestone order");
              nextOrder = result.getInt(1);
            }
          }
          String sql =
              "INSERT INTO jalon(objectif_id,libelle,fait,ordre) "
                  + "SELECT o.id,?,0,? FROM objectif o WHERE o.id=? AND o.user_id=?";
          try (PreparedStatement statement =
              connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, label);
            statement.setInt(2, nextOrder);
            statement.setLong(3, objectifId);
            statement.setLong(4, userId);
            if (statement.executeUpdate() != 1)
              throw new SQLException("Objective does not exist for profile");
            try (ResultSet keys = statement.getGeneratedKeys()) {
              if (!keys.next()) throw new SQLException("Generated key missing");
              return new Jalon(
                  keys.getLong(1), objectifId, label, false, Optional.empty(), nextOrder);
            }
          }
        });
  }

  @Override
  public Jalon setMilestoneDone(long userId, long milestoneId, boolean done) {
    return connections.transaction(
        "Unable to update objective milestone",
        connection -> {
          LocalDate today = done ? LocalDate.now() : null;
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "UPDATE jalon SET fait=?,date_fait=? WHERE id=? "
                      + "AND EXISTS (SELECT 1 FROM objectif WHERE id=jalon.objectif_id "
                      + "AND user_id=?)")) {
            statement.setInt(1, done ? 1 : 0);
            if (today == null) statement.setNull(2, Types.VARCHAR);
            else statement.setString(2, today.toString());
            statement.setLong(3, milestoneId);
            statement.setLong(4, userId);
            if (statement.executeUpdate() != 1) throw new SQLException("Milestone does not exist");
          }
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT j.* FROM jalon j JOIN objectif o ON o.id=j.objectif_id "
                      + "WHERE j.id=? AND o.user_id=?")) {
            statement.setLong(1, milestoneId);
            statement.setLong(2, userId);
            try (ResultSet result = statement.executeQuery()) {
              if (!result.next()) throw new SQLException("Milestone disappeared after update");
              return mapMilestone(result);
            }
          }
        });
  }

  @Override
  public boolean deleteMilestone(long userId, long milestoneId) {
    return connections.transaction(
        "Unable to delete objective milestone",
        connection -> {
          long objectifId;
          int order;
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT j.objectif_id,j.ordre FROM jalon j "
                      + "JOIN objectif o ON o.id=j.objectif_id "
                      + "WHERE j.id=? AND o.user_id=?")) {
            statement.setLong(1, milestoneId);
            statement.setLong(2, userId);
            try (ResultSet result = statement.executeQuery()) {
              if (!result.next()) return false;
              objectifId = result.getLong(1);
              order = result.getInt(2);
            }
          }
          try (PreparedStatement statement =
              connection.prepareStatement("SELECT 1 FROM programme WHERE objectif_id=?")) {
            statement.setLong(1, objectifId);
            try (ResultSet result = statement.executeQuery()) {
              if (result.next()) return false;
            }
          }
          try (PreparedStatement statement =
              connection.prepareStatement("DELETE FROM jalon WHERE id=?")) {
            statement.setLong(1, milestoneId);
            if (statement.executeUpdate() != 1) return false;
          }
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "UPDATE jalon SET ordre=ordre-1 WHERE objectif_id=? AND ordre>?")) {
            statement.setLong(1, objectifId);
            statement.setInt(2, order);
            statement.executeUpdate();
          }
          return true;
        });
  }

  @Override
  public Optional<Jalon> findMilestone(long userId, long milestoneId) {
    return connections.read(
        "Unable to read objective milestone",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT j.* FROM jalon j JOIN objectif o ON o.id=j.objectif_id "
                      + "WHERE j.id=? AND o.user_id=?")) {
            statement.setLong(1, milestoneId);
            statement.setLong(2, userId);
            try (ResultSet result = statement.executeQuery()) {
              return result.next() ? Optional.of(mapMilestone(result)) : Optional.empty();
            }
          }
        });
  }

  @Override
  public Jalon updateMilestone(long userId, long milestoneId, String label, LocalDate doneDate) {
    return connections.transaction(
        "Unable to edit objective milestone",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "UPDATE jalon SET libelle=?,"
                      + "date_fait=CASE WHEN fait=1 AND ? IS NOT NULL THEN ? ELSE date_fait END "
                      + "WHERE id=? AND EXISTS (SELECT 1 FROM objectif WHERE id=jalon.objectif_id "
                      + "AND user_id=?)")) {
            statement.setString(1, label);
            if (doneDate == null) {
              statement.setNull(2, Types.VARCHAR);
              statement.setNull(3, Types.VARCHAR);
            } else {
              statement.setString(2, doneDate.toString());
              statement.setString(3, doneDate.toString());
            }
            statement.setLong(4, milestoneId);
            statement.setLong(5, userId);
            if (statement.executeUpdate() != 1) throw new SQLException("Milestone does not exist");
          }
          try (PreparedStatement statement =
              connection.prepareStatement("SELECT * FROM jalon WHERE id=?")) {
            statement.setLong(1, milestoneId);
            try (ResultSet result = statement.executeQuery()) {
              if (!result.next()) throw new SQLException("Milestone disappeared after update");
              return mapMilestone(result);
            }
          }
        });
  }

  @Override
  public boolean isProgrammeObjective(long userId, long objectifId) {
    return connections.read(
        "Unable to read objective programme link",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT 1 FROM programme p JOIN objectif o ON o.id=p.objectif_id "
                      + "WHERE o.id=? AND o.user_id=?")) {
            statement.setLong(1, objectifId);
            statement.setLong(2, userId);
            try (ResultSet result = statement.executeQuery()) {
              return result.next();
            }
          }
        });
  }

  @Override
  public List<Long> findCompetenceIds(long userId, long objectifId) {
    return connections.read(
        "Unable to read objective skills",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT oc.competence_id FROM objectif_competence oc "
                      + "JOIN objectif o ON o.id=oc.objectif_id "
                      + "WHERE o.user_id=? AND o.id=? ORDER BY oc.competence_id")) {
            statement.setLong(1, userId);
            statement.setLong(2, objectifId);
            try (ResultSet result = statement.executeQuery()) {
              List<Long> ids = new ArrayList<>();
              while (result.next()) ids.add(result.getLong(1));
              return ids;
            }
          }
        });
  }

  @Override
  public void replaceCompetences(long userId, long objectifId, List<Long> competenceIds) {
    connections.transaction(
        "Unable to update objective skills",
        connection -> {
          try (PreparedStatement verify =
              connection.prepareStatement("SELECT 1 FROM objectif WHERE id=? AND user_id=?")) {
            verify.setLong(1, objectifId);
            verify.setLong(2, userId);
            try (ResultSet result = verify.executeQuery()) {
              if (!result.next()) throw new SQLException("Objective does not exist for profile");
            }
          }
          try (PreparedStatement delete =
              connection.prepareStatement(
                  "DELETE FROM objectif_competence WHERE objectif_id=? "
                      + "AND EXISTS (SELECT 1 FROM objectif WHERE id=? AND user_id=?)")) {
            delete.setLong(1, objectifId);
            delete.setLong(2, objectifId);
            delete.setLong(3, userId);
            delete.executeUpdate();
          }
          try (PreparedStatement insert =
              connection.prepareStatement(
                  "INSERT INTO objectif_competence(objectif_id,competence_id) "
                      + "SELECT o.id,? FROM objectif o WHERE o.id=? AND o.user_id=?")) {
            for (Long competenceId : competenceIds.stream().distinct().toList()) {
              insert.setLong(1, competenceId);
              insert.setLong(2, objectifId);
              insert.setLong(3, userId);
              insert.addBatch();
            }
            insert.executeBatch();
          }
          return null;
        });
  }

  private void bind(
      PreparedStatement statement, Objectif objectif, boolean update, LocalDateTime updatedAt)
      throws SQLException {
    int index = 1;
    if (!update) statement.setLong(index++, objectif.userId());
    statement.setString(index++, objectif.titre());
    statement.setString(index++, objectif.description());
    statement.setString(index++, objectif.type().name());
    statement.setString(index++, objectif.dateDebut().toString());
    statement.setString(index++, objectif.dateCible().toString());
    statement.setString(index++, objectif.statut().name());
    statement.setInt(index++, objectif.priorite());
    if (objectif.motifAbandon() == null || objectif.motifAbandon().isBlank())
      statement.setNull(index++, Types.VARCHAR);
    else statement.setString(index++, objectif.motifAbandon());
    if (update) {
      statement.setString(index++, updatedAt.toString());
      statement.setLong(index, objectif.id());
    } else {
      statement.setString(index++, objectif.dateCreation().toString());
      statement.setString(index, updatedAt.toString());
    }
  }

  private Objectif mapObjectif(ResultSet result) throws SQLException {
    return new Objectif(
        result.getLong("id"),
        result.getLong("user_id"),
        result.getString("titre"),
        result.getString("description"),
        ObjectifType.valueOf(result.getString("type")),
        LocalDate.parse(result.getString("date_debut")),
        parseDateTime(result.getString("date_cible")),
        ObjectifStatut.valueOf(result.getString("statut")),
        result.getInt("priorite"),
        result.getString("motif_abandon"),
        LocalDateTime.parse(result.getString("date_creation").replace(' ', 'T')),
        LocalDateTime.parse(result.getString("date_maj").replace(' ', 'T')));
  }

  private Jalon mapMilestone(ResultSet result) throws SQLException {
    String doneDate = result.getString("date_fait");
    return new Jalon(
        result.getLong("id"),
        result.getLong("objectif_id"),
        result.getString("libelle"),
        result.getInt("fait") != 0,
        doneDate == null ? Optional.empty() : Optional.of(LocalDate.parse(doneDate)),
        result.getInt("ordre"));
  }

  private LocalDateTime parseDateTime(String value) {
    String normalized = value.trim().replace(' ', 'T');
    if (normalized.matches("\\d{4}-\\d{2}-\\d{2}")) return LocalDate.parse(normalized).atTime(9, 0);
    return LocalDateTime.parse(normalized);
  }
}
