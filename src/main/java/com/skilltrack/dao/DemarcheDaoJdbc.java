package com.skilltrack.dao;

import com.skilltrack.config.ConnectionProvider;
import com.skilltrack.model.Demarche;
import com.skilltrack.model.DemarcheResultat;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class DemarcheDaoJdbc implements DemarcheDao {
  private final JdbcConnectionAccess connections;

  public DemarcheDaoJdbc(Connection connection) {
    this.connections = new JdbcConnectionAccess(connection);
  }

  public DemarcheDaoJdbc(ConnectionProvider connectionProvider) {
    this.connections = new JdbcConnectionAccess(connectionProvider);
  }

  @Override
  public Demarche create(long userId, Demarche demarche) {
    return connections.write(
        "Unable to create challenge step",
        connection -> {
          String sql =
              "INSERT INTO demarche(defi_id,description,date,resultat,notes,temps_passe_min) "
                  + "SELECT d.id,?,?,?,?,? FROM defi d WHERE d.id=? AND d.user_id=?";
          try (PreparedStatement statement =
              connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, demarche.description());
            statement.setString(2, demarche.date().toString());
            statement.setString(3, demarche.resultat().name());
            statement.setString(4, demarche.notes());
            if (demarche.tempsPasseMin() == null) statement.setNull(5, Types.INTEGER);
            else statement.setInt(5, demarche.tempsPasseMin());
            statement.setLong(6, demarche.defiId());
            statement.setLong(7, userId);
            if (statement.executeUpdate() != 1)
              throw new SQLException("Challenge does not exist for profile");
            try (ResultSet keys = statement.getGeneratedKeys()) {
              if (!keys.next()) throw new SQLException("Generated key missing");
              return new Demarche(
                  keys.getLong(1),
                  demarche.defiId(),
                  demarche.description(),
                  demarche.date(),
                  demarche.resultat(),
                  demarche.notes(),
                  demarche.tempsPasseMin());
            }
          }
        });
  }

  @Override
  public List<Demarche> findByDefiId(long userId, long defiId) {
    return connections.read(
        "Unable to read challenge steps",
        connection -> {
          String sql =
              "SELECT step.* FROM demarche step JOIN defi challenge ON challenge.id=step.defi_id "
                  + "WHERE challenge.user_id=? AND challenge.id=? "
                  + "ORDER BY step.date DESC,step.id DESC";
          try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, defiId);
            try (ResultSet result = statement.executeQuery()) {
              List<Demarche> values = new ArrayList<>();
              while (result.next()) values.add(mapStep(result));
              return values;
            }
          }
        });
  }

  @Override
  public List<Demarche> findByUserInRange(
      long userId, LocalDate fromInclusive, LocalDate toInclusive) {
    return connections.read(
        "Unable to read challenge steps in date range",
        connection -> {
          String sql =
              "SELECT step.* FROM demarche step JOIN defi challenge ON challenge.id=step.defi_id "
                  + "WHERE challenge.user_id=? AND date(step.date)>=? AND date(step.date)<=? "
                  + "ORDER BY step.date DESC,step.id DESC";
          try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setString(2, fromInclusive.toString());
            statement.setString(3, toInclusive.toString());
            try (ResultSet result = statement.executeQuery()) {
              List<Demarche> values = new ArrayList<>();
              while (result.next()) values.add(mapStep(result));
              return values;
            }
          }
        });
  }

  @Override
  public Map<Long, Integer> sumMinutesByDefi(long userId) {
    return connections.read(
        "Unable to aggregate challenge minutes",
        connection -> {
          String sql =
              "SELECT step.defi_id, COALESCE(SUM(step.temps_passe_min), 0) AS total_min "
                  + "FROM demarche step JOIN defi challenge ON challenge.id=step.defi_id "
                  + "WHERE challenge.user_id=? AND step.temps_passe_min IS NOT NULL "
                  + "GROUP BY step.defi_id";
          try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
              Map<Long, Integer> totals = new HashMap<>();
              while (result.next()) {
                totals.put(result.getLong(1), result.getInt(2));
              }
              return totals;
            }
          }
        });
  }

  private static Demarche mapStep(ResultSet result) throws SQLException {
    int minutes = result.getInt("temps_passe_min");
    Integer elapsedMinutes = result.wasNull() ? null : minutes;
    return new Demarche(
        result.getLong("id"),
        result.getLong("defi_id"),
        result.getString("description"),
        LocalDateTime.parse(result.getString("date").replace(' ', 'T')),
        DemarcheResultat.valueOf(result.getString("resultat")),
        result.getString("notes"),
        elapsedMinutes);
  }
}
