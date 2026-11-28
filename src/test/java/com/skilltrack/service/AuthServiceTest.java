package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skilltrack.config.DatabaseManager;
import com.skilltrack.util.ValidationException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class AuthServiceTest {
  @Test
  void providerBackedAuthenticationClosesItsShortLivedConnections() throws Exception {
    Path database = Files.createTempFile("skilltrack-auth-short-lived-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      ArrayList<Connection> openedConnections = new ArrayList<>();
      AuthService service =
          new AuthService(() -> {
            Connection connection = manager.openConnection();
            openedConnections.add(connection);
            return connection;
          });

      service.register("Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());

      assertThat(openedConnections).hasSize(1);
      assertThat(openedConnections.getFirst().isClosed()).isTrue();
    }
  }

  @Test
  void simultaneousFailedLoginsCannotLoseLockoutAttempts() throws Exception {
    Path database = Files.createTempFile("skilltrack-auth-concurrent-lock-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      AuthService service = new AuthService(manager::openConnection);
      service.register("Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());

      var executor = Executors.newFixedThreadPool(AuthService.MAX_FAILED_ATTEMPTS);
      var start = new CountDownLatch(1);
      try {
        var attempts =
            java.util.stream.IntStream.range(0, AuthService.MAX_FAILED_ATTEMPTS)
                .mapToObj(ignored ->
                    executor.submit(() -> {
                      start.await();
                      return new AuthService(manager::openConnection)
                          .authenticate("ada@example.com", "WrongPassword1!".toCharArray());
                    }))
                .toList();
        start.countDown();

        for (var attempt : attempts) assertThat(attempt.get()).isFalse();
      } finally {
        executor.shutdownNow();
      }

      assertThat(service.authenticate("ada@example.com", "StrongPassword1!".toCharArray()))
          .isFalse();
    }
  }

  @Test
  void registersAndAuthenticatesLocalAccount() throws Exception {
    Path database = Files.createTempFile("skilltrack-auth-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      AuthService service = new AuthService(manager.getConnection());
      assertThat(service.hasRegisteredAccount()).isFalse();
      service.register("Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());
      assertThat(service.hasRegisteredAccount()).isTrue();
      assertThat(service.authenticate("ada@example.com", "StrongPassword1!".toCharArray()))
          .isTrue();
      assertThat(service.authenticate("ada@example.com", "WrongPassword1!".toCharArray()))
          .isFalse();
    }
  }

  @Test
  void rejectsWeakPassword() throws Exception {
    Path database = Files.createTempFile("skilltrack-auth-policy-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      AuthService service = new AuthService(manager.getConnection());
      assertThatThrownBy(
              () -> service.register("Ada", "ada@example.com", "Architecte", "weak".toCharArray()))
          .isInstanceOf(ValidationException.class);
    }
  }

  @Test
  void resetsPasswordWithRecoveryCodeAndRotatesIt() throws Exception {
    Path database = Files.createTempFile("skilltrack-auth-reset-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      AuthService service = new AuthService(manager.getConnection());
      String code =
          service.register(
              "Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());

      String nextCode =
          service.resetPassword("ada@example.com", code, "NewStrongPassword2!".toCharArray());

      assertThat(service.authenticate("ada@example.com", "NewStrongPassword2!".toCharArray()))
          .isTrue();
      assertThat(service.authenticate("ada@example.com", "StrongPassword1!".toCharArray()))
          .isFalse();
      assertThat(nextCode).isNotEqualTo(code);
      assertThatThrownBy(() ->
              service.resetPassword(
                  "ada@example.com", code, "AnotherStrongPassword3!".toCharArray()))
          .isInstanceOf(ValidationException.class);
    }
  }

  @Test
  void resetAcceptsRecoveryCodeTypedLoosely() throws Exception {
    Path database = Files.createTempFile("skilltrack-auth-reset-loose-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      AuthService service = new AuthService(manager.getConnection());
      String code =
          service.register(
              "Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());

      service.resetPassword(
          "ada@example.com",
          " " + code.toLowerCase().replace("-", " ") + " ",
          "NewStrongPassword2!".toCharArray());

      assertThat(service.authenticate("ada@example.com", "NewStrongPassword2!".toCharArray()))
          .isTrue();
    }
  }

  @Test
  void resetRequiresTheRecoveryCode() throws Exception {
    Path database = Files.createTempFile("skilltrack-auth-reset-denied-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      AuthService service = new AuthService(manager.getConnection());
      service.register("Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());

      assertThatThrownBy(() ->
              service.resetPassword(
                  "ada@example.com",
                  "AAAA-AAAA-AAAA-AAAA-AAAA",
                  "NewStrongPassword2!".toCharArray()))
          .isInstanceOf(ValidationException.class);
      assertThatThrownBy(() ->
              service.resetPassword("ada@example.com", "", "NewStrongPassword2!".toCharArray()))
          .isInstanceOf(ValidationException.class);
      assertThat(service.authenticate("ada@example.com", "StrongPassword1!".toCharArray()))
          .isTrue();
    }
  }

  @Test
  void registrationCannotOverwriteAnExistingAccount() throws Exception {
    Path database = Files.createTempFile("skilltrack-auth-overwrite-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      AuthService service = new AuthService(manager.getConnection());
      service.register("Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());

      assertThatThrownBy(() ->
              service.register(
                  "Intrus", "intrus@example.com", "", "IntruderPassword9!".toCharArray()))
          .isInstanceOf(ValidationException.class);

      assertThat(service.authenticate("ada@example.com", "StrongPassword1!".toCharArray()))
          .isTrue();
      assertThat(service.authenticate("intrus@example.com", "IntruderPassword9!".toCharArray()))
          .isFalse();
    }
  }

  @Test
  void singleWrongPasswordDoesNotLockTheAccount() throws Exception {
    Path database = Files.createTempFile("skilltrack-auth-onefail-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      AuthService service = new AuthService(manager.getConnection());
      service.register("Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());

      assertThat(service.authenticate("ada@example.com", "WrongPassword1!".toCharArray()))
          .isFalse();
      assertThat(service.authenticate("ada@example.com", "StrongPassword1!".toCharArray()))
          .isTrue();
    }
  }

  @Test
  void repeatedFailuresLockTheAccountEvenForTheRightPassword() throws Exception {
    Path database = Files.createTempFile("skilltrack-auth-lock-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      AuthService service = new AuthService(manager.getConnection());
      service.register("Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());

      for (int attempt = 0; attempt < AuthService.MAX_FAILED_ATTEMPTS; attempt++) {
        assertThat(service.authenticate("ada@example.com", "WrongPassword1!".toCharArray()))
            .isFalse();
      }

      assertThat(service.authenticate("ada@example.com", "StrongPassword1!".toCharArray()))
          .isFalse();
    }
  }

  @Test
  void lockDurationGrowsThenIsCapped() {
    assertThat(AuthService.lockMinutes(AuthService.MAX_FAILED_ATTEMPTS)).isEqualTo(5);
    assertThat(AuthService.lockMinutes(AuthService.MAX_FAILED_ATTEMPTS + 1)).isEqualTo(10);
    assertThat(AuthService.lockMinutes(AuthService.MAX_FAILED_ATTEMPTS + 2)).isEqualTo(20);
    assertThat(AuthService.lockMinutes(1_000)).isEqualTo(60);
  }

  @Test
  void regeneratingTheRecoveryCodeRequiresThePasswordAndInvalidatesTheOldCode() throws Exception {
    Path database = Files.createTempFile("skilltrack-auth-regen-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      AuthService service = new AuthService(manager.getConnection());
      String original =
          service.register(
              "Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());

      assertThatThrownBy(() ->
              service.regenerateRecoveryCode("ada@example.com", "WrongPassword1!".toCharArray()))
          .isInstanceOf(ValidationException.class);

      String replacement =
          service.regenerateRecoveryCode("ada@example.com", "StrongPassword1!".toCharArray());

      assertThat(replacement).isNotEqualTo(original);
      assertThatThrownBy(() ->
              service.resetPassword(
                  "ada@example.com", original, "NewStrongPassword2!".toCharArray()))
          .isInstanceOf(ValidationException.class);
      service.resetPassword("ada@example.com", replacement, "NewStrongPassword2!".toCharArray());
    }
  }

  @Test
  void rememberedSessionRotatesOnUseAndCanBeRevoked() throws Exception {
    Path database = Files.createTempFile("skilltrack-remembered-session-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      AuthService service = new AuthService(manager.getConnection());
      service.register("Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());

      String original = service.createRememberedSession("ada@example.com");
      var renewed = service.rotateRememberedSession(original);

      assertThat(renewed).isPresent();
      assertThat(renewed.orElseThrow()).isNotEqualTo(original);
      assertThat(service.rotateRememberedSession(original)).isEmpty();
      service.revokeRememberedSession();
      assertThat(service.rotateRememberedSession(renewed.orElseThrow())).isEmpty();
    }
  }

  @Test
  void passwordResetRevokesRememberedSession() throws Exception {
    Path database = Files.createTempFile("skilltrack-remembered-reset-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      AuthService service = new AuthService(manager.getConnection());
      String code =
          service.register(
              "Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());
      String token = service.createRememberedSession("ada@example.com");

      service.resetPassword("ada@example.com", code, "NewStrongPassword2!".toCharArray());

      assertThat(service.rotateRememberedSession(token)).isEmpty();
    }
  }

  @Test
  void expiredRememberedSessionCannotBeRenewed() throws Exception {
    Path database = Files.createTempFile("skilltrack-remembered-expired-", ".db");
    try (DatabaseManager manager = DatabaseManager.forPath(database)) {
      manager.initialize();
      AuthService service = new AuthService(manager.getConnection());
      service.register("Ada", "ada@example.com", "Architecte", "StrongPassword1!".toCharArray());
      String token = service.createRememberedSession("ada@example.com");
      try (var statement = manager.getConnection().createStatement()) {
        statement.executeUpdate(
            "UPDATE remembered_session SET expires_at='2000-01-01T00:00:00' WHERE id=1");
        manager.getConnection().commit();
      }

      assertThat(service.rotateRememberedSession(token)).isEmpty();
    }
  }
}
