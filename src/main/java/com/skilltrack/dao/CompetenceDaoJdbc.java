package com.skilltrack.dao;

import com.skilltrack.config.ConnectionProvider;
import com.skilltrack.model.Competence;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class CompetenceDaoJdbc implements CompetenceDao {
  private final JdbcConnectionAccess connections;

  public CompetenceDaoJdbc(Connection connection) {
    this.connections = new JdbcConnectionAccess(connection);
  }

  public CompetenceDaoJdbc(ConnectionProvider connectionProvider) {
    this.connections = new JdbcConnectionAccess(connectionProvider);
  }

  @Override
  public Competence create(Competence competence) {
    return connections.write(
        "Unable to create skill",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "INSERT INTO competence(nom,niveau_actuel,niveau_cible,categorie) "
                      + "VALUES(?,?,?,?)",
                  Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, competence);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
              if (!keys.next()) throw new SQLException("Generated key missing");
              return new Competence(
                  keys.getLong(1),
                  competence.nom().trim(),
                  competence.niveauActuel(),
                  competence.niveauCible(),
                  competence.categorie());
            }
          }
        });
  }

  @Override
  public List<Competence> findAll() {
    return connections.read(
        "Unable to read skills",
        connection -> {
          try (PreparedStatement statement =
                  connection.prepareStatement("SELECT * FROM competence ORDER BY categorie,nom");
              ResultSet result = statement.executeQuery()) {
            List<Competence> values = new ArrayList<>();
            while (result.next()) values.add(map(result));
            return values;
          }
        });
  }

  @Override
  public Optional<Competence> findById(long id) {
    return connections.read(
        "Unable to read skill",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement("SELECT * FROM competence WHERE id=?")) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
              return result.next() ? Optional.of(map(result)) : Optional.empty();
            }
          }
        });
  }

  @Override
  public Competence update(Competence competence) {
    return connections.write(
        "Unable to update skill",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "UPDATE competence SET nom=?,niveau_actuel=?,niveau_cible=?,categorie=? "
                      + "WHERE id=?")) {
            statement.setString(1, competence.nom().trim());
            statement.setInt(2, competence.niveauActuel());
            statement.setInt(3, competence.niveauCible());
            statement.setString(4, competence.categorie());
            statement.setLong(5, competence.id());
            if (statement.executeUpdate() != 1) throw new SQLException("Skill does not exist");
            return competence;
          }
        });
  }

  @Override
  public boolean delete(long id) {
    return connections.write(
        "Unable to delete skill",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement("DELETE FROM competence WHERE id=?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() == 1;
          }
        });
  }

  private void bind(PreparedStatement statement, Competence competence) throws SQLException {
    statement.setString(1, competence.nom().trim());
    statement.setInt(2, competence.niveauActuel());
    statement.setInt(3, competence.niveauCible());
    statement.setString(4, competence.categorie());
  }

  private Competence map(ResultSet result) throws SQLException {
    return new Competence(
        result.getLong("id"),
        result.getString("nom"),
        result.getInt("niveau_actuel"),
        result.getInt("niveau_cible"),
        result.getString("categorie"));
  }
}
