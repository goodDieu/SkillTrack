package com.skilltrack.dao;

import com.skilltrack.config.ConnectionProvider;
import com.skilltrack.model.Notification;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class NotificationDaoJdbc implements NotificationDao {
  private final JdbcConnectionAccess connections;

  public NotificationDaoJdbc(Connection connection) {
    this.connections = new JdbcConnectionAccess(connection);
  }

  public NotificationDaoJdbc(ConnectionProvider connectionProvider) {
    this.connections = new JdbcConnectionAccess(connectionProvider);
  }

  @Override
  public Notification create(Notification notification) {
    return connections.write(
        "Unable to create notification",
        connection -> {
          String sql =
              "INSERT INTO notification(user_id,type,message,date_creation,lu,ref_type,ref_id,canal) "
                  + "VALUES(?,?,?,?,?,?,?,?)";
          try (PreparedStatement statement =
              connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, notification);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
              if (!keys.next()) throw new SQLException("Generated key missing");
              return withId(notification, keys.getLong(1));
            }
          }
        });
  }

  @Override
  public Optional<Notification> createWeeklyRecapIfAbsent(Notification notification) {
    if (!"RECAP_HEBDO".equals(notification.type())
        || !"SEMAINE".equals(notification.refType())
        || notification.refId() == null) {
      throw new IllegalArgumentException("Invalid weekly recap notification");
    }
    return createOnce(notification);
  }

  @Override
  public Optional<Notification> createOnce(Notification notification) {
    if (notification.refType() == null || notification.refId() == null) {
      throw new IllegalArgumentException("A generated notification needs a reference");
    }
    return connections.transaction(
        "Unable to create generated notification",
        connection -> {
          try (PreparedStatement emission =
              connection.prepareStatement(
                  "INSERT INTO notification_emise(user_id,type,ref_type,ref_id,date_emission) "
                      + "VALUES(?,?,?,?,?) ON CONFLICT DO NOTHING")) {
            emission.setLong(1, notification.userId());
            emission.setString(2, notification.type());
            emission.setString(3, notification.refType());
            emission.setLong(4, notification.refId());
            emission.setString(5, notification.dateCreation().toString());
            if (emission.executeUpdate() == 0) return Optional.empty();
          }
          // The unique indexes on notification stay a second guard for rows older than the
          // emission register.
          String sql =
              "INSERT INTO notification(user_id,type,message,date_creation,lu,ref_type,ref_id,canal) "
                  + "VALUES(?,?,?,?,?,?,?,?) ON CONFLICT DO NOTHING";
          try (PreparedStatement statement =
              connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, notification);
            if (statement.executeUpdate() == 0) return Optional.empty();
            try (ResultSet keys = statement.getGeneratedKeys()) {
              if (!keys.next()) throw new SQLException("Generated key missing");
              return Optional.of(withId(notification, keys.getLong(1)));
            }
          }
        });
  }

  @Override
  public boolean wasEmitted(long userId, String type, String referenceType, long referenceId) {
    return connections.read(
        "Unable to check emitted notifications",
        connection -> {
          String sql =
              "SELECT 1 FROM notification_emise WHERE user_id=? AND type=? AND ref_type=? "
                  + "AND ref_id=? LIMIT 1";
          try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setString(2, type);
            statement.setString(3, referenceType);
            statement.setLong(4, referenceId);
            try (ResultSet result = statement.executeQuery()) {
              return result.next();
            }
          }
        });
  }

  @Override
  public List<Notification> findAllForUser(long userId) {
    return connections.read(
        "Unable to read notifications",
        connection -> {
          String sql =
              "SELECT * FROM notification WHERE user_id=? ORDER BY date_creation DESC,id DESC";
          try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
              List<Notification> values = new ArrayList<>();
              while (result.next()) values.add(map(result));
              return values;
            }
          }
        });
  }

  @Override
  public boolean exists(long userId, String type, String referenceType, long referenceId) {
    return connections.read(
        "Unable to check notification duplicates",
        connection -> {
          String sql =
              "SELECT 1 FROM notification WHERE user_id=? AND type=? AND ref_type=? AND ref_id=? "
                  + "LIMIT 1";
          try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setString(2, type);
            statement.setString(3, referenceType);
            statement.setLong(4, referenceId);
            try (ResultSet result = statement.executeQuery()) {
              return result.next();
            }
          }
        });
  }

  @Override
  public int countUnread(long userId) {
    return connections.read(
        "Unable to count unread notifications",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "SELECT COUNT(*) FROM notification WHERE user_id=? AND lu=0")) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
              return result.next() ? result.getInt(1) : 0;
            }
          }
        });
  }

  @Override
  public boolean markRead(long userId, long id) {
    return connections.write(
        "Unable to mark notification as read",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "UPDATE notification SET lu=1 WHERE user_id=? AND id=?")) {
            statement.setLong(1, userId);
            statement.setLong(2, id);
            return statement.executeUpdate() == 1;
          }
        });
  }

  @Override
  public int markAllRead(long userId) {
    return connections.write(
        "Unable to mark notifications as read",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "UPDATE notification SET lu=1 WHERE user_id=? AND lu=0")) {
            statement.setLong(1, userId);
            return statement.executeUpdate();
          }
        });
  }

  @Override
  public boolean delete(long userId, long id) {
    return connections.write(
        "Unable to delete notification",
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement("DELETE FROM notification WHERE user_id=? AND id=?")) {
            statement.setLong(1, userId);
            statement.setLong(2, id);
            return statement.executeUpdate() == 1;
          }
        });
  }

  private void bind(PreparedStatement statement, Notification notification) throws SQLException {
    statement.setLong(1, notification.userId());
    statement.setString(2, notification.type());
    statement.setString(3, notification.message());
    statement.setString(4, notification.dateCreation().toString());
    statement.setInt(5, notification.lu() ? 1 : 0);
    statement.setString(6, notification.refType());
    if (notification.refId() == null) statement.setNull(7, java.sql.Types.INTEGER);
    else statement.setLong(7, notification.refId());
    statement.setString(8, notification.canal());
  }

  private Notification withId(Notification notification, long id) {
    return new Notification(
        id,
        notification.userId(),
        notification.type(),
        notification.message(),
        notification.dateCreation(),
        notification.lu(),
        notification.refType(),
        notification.refId(),
        notification.canal());
  }

  private Notification map(ResultSet result) throws SQLException {
    Object rawId = result.getObject("ref_id");
    return new Notification(
        result.getLong("id"),
        result.getLong("user_id"),
        result.getString("type"),
        result.getString("message"),
        LocalDateTime.parse(result.getString("date_creation").replace(' ', 'T')),
        result.getInt("lu") != 0,
        result.getString("ref_type"),
        rawId == null ? null : ((Number) rawId).longValue(),
        result.getString("canal"));
  }
}
