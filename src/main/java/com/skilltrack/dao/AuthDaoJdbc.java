package com.skilltrack.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

public final class AuthDaoJdbc {
  private static final DateTimeFormatter FIXED_TIMESTAMP =
      DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS");
  private final Connection connection;

  public AuthDaoJdbc(Connection connection) {
    this.connection = connection;
  }

  public static String formatTimestamp(LocalDateTime dateTime) {
    return dateTime == null ? null : dateTime.format(FIXED_TIMESTAMP);
  }

  public static LocalDateTime parseTimestamp(String raw) {
    if (raw == null || raw.isBlank()) return null;
    return LocalDateTime.parse(raw.trim().replace(' ', 'T'));
  }

  public static boolean isLockedAt(String lockedUntil, LocalDateTime now) {
    LocalDateTime parsed = parseTimestamp(lockedUntil);
    return parsed != null && parsed.isAfter(now);
  }

  public boolean hasRegisteredAccount() {
    try (PreparedStatement statement =
            connection.prepareStatement(
                "SELECT 1 FROM utilisateur WHERE mot_de_passe_hash IS NOT NULL "
                    + "AND mot_de_passe_hash <> '' LIMIT 1");
        ResultSet result = statement.executeQuery()) {
      return result.next();
    } catch (SQLException exception) {
      throw new DaoException("Unable to inspect local account", exception);
    }
  }

  public Optional<SecurityState> findSecurityState(String email) {
    String sql =
        "SELECT mot_de_passe_hash,mot_de_passe_sel,mot_de_passe_iterations,"
            + "compte_verrouille_jusqua,code_recuperation_hash,code_recuperation_sel "
            + "FROM utilisateur WHERE LOWER(email)=LOWER(?)";
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setString(1, email.trim());
      try (ResultSet result = statement.executeQuery()) {
        if (!result.next()) return Optional.empty();
        return Optional.of(
            new SecurityState(
                result.getString("mot_de_passe_hash"),
                result.getString("mot_de_passe_sel"),
                result.getInt("mot_de_passe_iterations"),
                result.getString("compte_verrouille_jusqua"),
                result.getString("code_recuperation_hash"),
                result.getString("code_recuperation_sel")));
      }
    } catch (SQLException exception) {
      throw new DaoException("Unable to read local account security data", exception);
    }
  }

  public void recordSuccessfulLogin(String email, LocalDateTime now) {
    executeUpdate(
        "UPDATE utilisateur SET derniere_connexion=?,compte_verrouille_jusqua=NULL,"
            + "tentatives_echouees=0 WHERE LOWER(email)=LOWER(?)",
        "Unable to update local account login",
        formatTimestamp(now),
        email.trim());
  }

  public void recordFailedAttempt(
      String email,
      String lockAfterFiveFailures,
      String lockAfterSixFailures,
      String lockAfterSevenFailures,
      String lockAfterEightFailures,
      String lockAfterNineOrMoreFailures) {
    executeUpdate(
        "UPDATE utilisateur SET tentatives_echouees=tentatives_echouees+1,"
            + "compte_verrouille_jusqua=CASE "
            + "WHEN tentatives_echouees+1>=9 THEN ? "
            + "WHEN tentatives_echouees+1=8 THEN ? "
            + "WHEN tentatives_echouees+1=7 THEN ? "
            + "WHEN tentatives_echouees+1=6 THEN ? "
            + "WHEN tentatives_echouees+1=5 THEN ? "
            + "ELSE compte_verrouille_jusqua END "
            + "WHERE LOWER(email)=LOWER(?)",
        "Unable to record failed login",
        lockAfterNineOrMoreFailures,
        lockAfterEightFailures,
        lockAfterSevenFailures,
        lockAfterSixFailures,
        lockAfterFiveFailures,
        email.trim());
  }

  public boolean register(
      String name,
      String email,
      String career,
      String passwordHash,
      String passwordSalt,
      int iterations,
      String recoveryHash,
      String recoverySalt) {
    String sql =
        "UPDATE utilisateur SET nom=?,email=?,objectif_carriere=?,"
            + "mot_de_passe_hash=?,mot_de_passe_sel=?,mot_de_passe_iterations=?,"
            + "code_recuperation_hash=?,code_recuperation_sel=?,"
            + "tentatives_echouees=0,compte_verrouille_jusqua=NULL "
            + "WHERE id=(SELECT id FROM utilisateur ORDER BY id LIMIT 1) "
            + "AND (mot_de_passe_hash IS NULL OR mot_de_passe_hash='')";
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setString(1, name.trim());
      statement.setString(2, email.trim());
      statement.setString(3, career == null ? "" : career.trim());
      statement.setString(4, passwordHash);
      statement.setString(5, passwordSalt);
      statement.setInt(6, iterations);
      statement.setString(7, recoveryHash);
      statement.setString(8, recoverySalt);
      boolean registered = statement.executeUpdate() == 1;
      if (!registered) {
        connection.rollback();
        return false;
      }
      revokeRememberedSessionWithinTransaction();
      connection.commit();
      return true;
    } catch (SQLException exception) {
      rollback(exception);
      throw new DaoException("Unable to register local account", exception);
    }
  }

  public boolean updatePassword(
      String email, String passwordHash, String passwordSalt, int iterations) {
    String sql =
        "UPDATE utilisateur SET mot_de_passe_hash=?,mot_de_passe_sel=?,"
            + "mot_de_passe_iterations=? WHERE LOWER(email)=LOWER(?)";
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setString(1, passwordHash);
      statement.setString(2, passwordSalt);
      statement.setInt(3, iterations);
      statement.setString(4, email.trim());
      if (statement.executeUpdate() != 1) {
        connection.rollback();
        return false;
      }
      revokeRememberedSessionWithinTransaction();
      connection.commit();
      return true;
    } catch (SQLException exception) {
      rollback(exception);
      throw new DaoException("Unable to update local password", exception);
    }
  }

  public void upgradePasswordHash(
      String email, String passwordHash, String passwordSalt, int iterations) {
    executeUpdate(
        "UPDATE utilisateur SET mot_de_passe_hash=?,mot_de_passe_sel=?,"
            + "mot_de_passe_iterations=? WHERE LOWER(email)=LOWER(?)",
        "Unable to upgrade local password hash",
        passwordHash,
        passwordSalt,
        iterations,
        email.trim());
  }

  public boolean resetPassword(
      String email,
      String passwordHash,
      String passwordSalt,
      int iterations,
      String recoveryHash,
      String recoverySalt,
      String expectedRecoveryHash) {
    String sql =
        "UPDATE utilisateur SET mot_de_passe_hash=?,mot_de_passe_sel=?,"
            + "mot_de_passe_iterations=?,code_recuperation_hash=?,code_recuperation_sel=?,"
            + "tentatives_echouees=0,compte_verrouille_jusqua=NULL "
            + "WHERE LOWER(email)=LOWER(?) AND code_recuperation_hash=?";
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setString(1, passwordHash);
      statement.setString(2, passwordSalt);
      statement.setInt(3, iterations);
      statement.setString(4, recoveryHash);
      statement.setString(5, recoverySalt);
      statement.setString(6, email.trim());
      statement.setString(7, expectedRecoveryHash);
      if (statement.executeUpdate() != 1) {
        connection.rollback();
        return false;
      }
      revokeRememberedSessionWithinTransaction();
      connection.commit();
      return true;
    } catch (SQLException exception) {
      rollback(exception);
      throw new DaoException("Unable to reset local password", exception);
    }
  }

  public boolean updateRecoveryCode(String email, String recoveryHash, String recoverySalt) {
    return executeUpdate(
        "UPDATE utilisateur SET code_recuperation_hash=?,code_recuperation_sel=? "
            + "WHERE LOWER(email)=LOWER(?)",
        "Unable to update recovery code",
        recoveryHash,
        recoverySalt,
        email.trim());
  }

  public boolean createRememberedSession(String email, String tokenHash, LocalDateTime expiresAt) {
    String sql =
        "INSERT INTO remembered_session(id,user_id,token_hash,expires_at) "
            + "SELECT 1,id,?,? FROM utilisateur WHERE LOWER(email)=LOWER(?) "
            + "ON CONFLICT(id) DO UPDATE SET user_id=excluded.user_id,"
            + "token_hash=excluded.token_hash,expires_at=excluded.expires_at";
    return executeUpdate(
        sql, "Unable to create remembered session", tokenHash, formatTimestamp(expiresAt), email);
  }

  public boolean hasValidRememberedSession(String tokenHash, LocalDateTime now) {
    String sql =
        "SELECT rs.expires_at, u.compte_verrouille_jusqua "
            + "FROM remembered_session rs "
            + "JOIN utilisateur u ON u.id = rs.user_id "
            + "WHERE rs.id = 1 AND rs.token_hash = ? "
            + "AND u.mot_de_passe_hash IS NOT NULL AND u.mot_de_passe_hash <> ''";
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setString(1, tokenHash);
      try (ResultSet result = statement.executeQuery()) {
        if (!result.next()) return false;
        LocalDateTime expiresAt = parseTimestamp(result.getString("expires_at"));
        String lockedUntil = result.getString("compte_verrouille_jusqua");
        return expiresAt != null && expiresAt.isAfter(now) && !isLockedAt(lockedUntil, now);
      }
    } catch (SQLException exception) {
      throw new DaoException("Unable to inspect remembered session", exception);
    }
  }

  public boolean rotateRememberedSession(
      String oldTokenHash, String replacementHash, LocalDateTime now, LocalDateTime expiresAt) {
    String inspectSql =
        "SELECT rs.user_id, rs.expires_at, u.compte_verrouille_jusqua "
            + "FROM remembered_session rs "
            + "JOIN utilisateur u ON u.id = rs.user_id "
            + "WHERE rs.id = 1 AND rs.token_hash = ? "
            + "AND u.mot_de_passe_hash IS NOT NULL AND u.mot_de_passe_hash <> ''";
    try {
      long userId;
      try (PreparedStatement inspect = connection.prepareStatement(inspectSql)) {
        inspect.setString(1, oldTokenHash);
        try (ResultSet result = inspect.executeQuery()) {
          if (!result.next()) {
            connection.rollback();
            return false;
          }
          LocalDateTime currentExpiry = parseTimestamp(result.getString("expires_at"));
          String lockedUntil = result.getString("compte_verrouille_jusqua");
          if (currentExpiry == null
              || !currentExpiry.isAfter(now)
              || isLockedAt(lockedUntil, now)) {
            connection.rollback();
            return false;
          }
          userId = result.getLong("user_id");
        }
      }
      try (PreparedStatement updateSession =
          connection.prepareStatement(
              "UPDATE remembered_session SET token_hash=?, expires_at=? "
                  + "WHERE id=1 AND token_hash=?")) {
        updateSession.setString(1, replacementHash);
        updateSession.setString(2, formatTimestamp(expiresAt));
        updateSession.setString(3, oldTokenHash);
        if (updateSession.executeUpdate() != 1) {
          connection.rollback();
          return false;
        }
      }
      try (PreparedStatement loginUpdate =
          connection.prepareStatement(
              "UPDATE utilisateur SET derniere_connexion=? WHERE id=?")) {
        loginUpdate.setString(1, formatTimestamp(now));
        loginUpdate.setLong(2, userId);
        loginUpdate.executeUpdate();
      }
      connection.commit();
      return true;
    } catch (SQLException exception) {
      rollback(exception);
      throw new DaoException("Unable to rotate remembered session", exception);
    }
  }

  public void revokeRememberedSession() {
    executeUpdate(
        "DELETE FROM remembered_session WHERE id=1", "Unable to revoke remembered session");
  }

  private boolean executeUpdate(String sql, String message, Object... parameters) {
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      for (int index = 0; index < parameters.length; index++) {
        statement.setObject(
            index + 1,
            parameters[index] instanceof LocalDateTime dateTime
                ? formatTimestamp(dateTime)
                : parameters[index]);
      }
      int updated = statement.executeUpdate();
      connection.commit();
      return updated == 1;
    } catch (SQLException exception) {
      rollback(exception);
      throw new DaoException(message, exception);
    }
  }

  private void revokeRememberedSessionWithinTransaction() throws SQLException {
    try (PreparedStatement statement =
        connection.prepareStatement("DELETE FROM remembered_session WHERE id=1")) {
      statement.executeUpdate();
    }
  }

  private void rollback(SQLException exception) {
    try {
      connection.rollback();
    } catch (SQLException rollbackException) {
      exception.addSuppressed(rollbackException);
    }
  }

  public record SecurityState(
      String passwordHash,
      String passwordSalt,
      int passwordIterations,
      String lockedUntil,
      String recoveryHash,
      String recoverySalt) {}
}
