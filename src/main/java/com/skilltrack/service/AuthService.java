package com.skilltrack.service;

import com.skilltrack.config.ConnectionProvider;
import com.skilltrack.dao.AuthDaoJdbc;
import com.skilltrack.dao.AuthDaoJdbc.SecurityState;
import com.skilltrack.util.PasswordHasher;
import com.skilltrack.util.RecoveryCode;
import com.skilltrack.util.ValidationException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

/** Local account registration, authentication and password changes. */
public final class AuthService {
  private static final Pattern EMAIL =
      Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

  /** Échecs consécutifs tolérés avant le premier verrouillage. */
  static final int MAX_FAILED_ATTEMPTS = 5;

  private static final long BASE_LOCK_MINUTES = 5;
  private static final long MAX_LOCK_MINUTES = 60;
  private static final String INVALID_RECOVERY =
      "Code de récupération invalide, absent ou compte temporairement verrouillé";
  private static final String DUMMY_SALT =
      Base64.getEncoder().encodeToString(new byte[16]);
  private static final String DUMMY_HASH =
      Base64.getEncoder().encodeToString(new byte[32]);

  private final ConnectionProvider connectionProvider;
  private final java.sql.Connection borrowedConnection;
  private final PasswordHasher hasher;
  private final SecureRandom secureRandom = new SecureRandom();

  public AuthService(java.sql.Connection connection) {
    this.connectionProvider = null;
    this.borrowedConnection = connection;
    this.hasher = new PasswordHasher();
  }

  public AuthService(ConnectionProvider connectionProvider) {
    this.connectionProvider = connectionProvider;
    this.borrowedConnection = null;
    this.hasher = new PasswordHasher();
  }

  public boolean hasRegisteredAccount() {
    return withDao(AuthDaoJdbc::hasRegisteredAccount);
  }

  public boolean authenticate(String email, char[] password) {
    validateEmail(email);
    Optional<SecurityState> account = withDao(dao -> dao.findSecurityState(email));
    if (account.isEmpty()) {
      // Constant-work mitigation against account enumeration timing oracles.
      char[] candidate = password == null ? new char[0] : password.clone();
      try {
        hasher.matches(candidate, DUMMY_SALT, DUMMY_HASH, PasswordHasher.ITERATIONS);
      } finally {
        Arrays.fill(candidate, '\0');
      }
      return false;
    }
    SecurityState state = account.get();
    if (isLocked(state.lockedUntil())) return false;
    int storedIterations = state.passwordIterations();
    int iterations = storedIterations > 0 ? storedIterations : PasswordHasher.ITERATIONS;
    boolean matches =
        hasher.matches(password, state.passwordSalt(), state.passwordHash(), iterations);
    if (!matches) {
      recordFailedAttempt(email);
      return false;
    }

    withDao(
        dao -> {
          dao.recordSuccessfulLogin(email, LocalDateTime.now());
          return null;
        });
    if (storedIterations > 0 && storedIterations != PasswordHasher.ITERATIONS) {
      upgradePasswordHash(email, password);
    }
    return true;
  }

  public String createRememberedSession(String email) {
    validateEmail(email);
    String token = newToken();
    if (!withDao(
        dao ->
            dao.createRememberedSession(
                email.trim(), hashToken(token), LocalDateTime.now().plus(Duration.ofDays(30))))) {
      throw new IllegalStateException("Cannot create remembered session for local account");
    }
    return token;
  }

  public boolean hasValidRememberedSession(String token) {
    if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) return false;
    return withDao(dao -> dao.hasValidRememberedSession(hashToken(token), LocalDateTime.now()));
  }

  public Optional<String> rotateRememberedSession(String token) {
    if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) return Optional.empty();
    String replacement = newToken();
    LocalDateTime now = LocalDateTime.now();
    if (!withDao(
        dao ->
            dao.rotateRememberedSession(
                hashToken(token), hashToken(replacement), now, now.plus(Duration.ofDays(30))))) {
      return Optional.empty();
    }
    return Optional.of(replacement);
  }

  public void revokeRememberedSession() {
    withDao(
        dao -> {
          dao.revokeRememberedSession();
          return null;
        });
  }

  /**
   * Crée le compte local. Refuse d'écraser un compte déjà enregistré : sans cette garde, n'importe
   * qui pouvant ouvrir l'application remplacerait les identifiants existants.
   *
   * @return le code de récupération, à afficher une seule fois à l'utilisateur
   */
  public String register(String name, String email, String career, char[] password) {
    validateRegistration(name, email, career, password);
    String passwordSalt = hasher.createSalt();
    char[] copy = password.clone();
    String passwordHash;
    try {
      passwordHash = hasher.hash(copy, passwordSalt);
    } finally {
      Arrays.fill(copy, '\0');
    }
    RecoveryMaterial recovery = newRecoveryMaterial();
    if (!withDao(
        dao ->
            dao.register(
                name,
                email,
                career,
                passwordHash,
                passwordSalt,
                PasswordHasher.ITERATIONS,
                recovery.hash(),
                recovery.salt()))) {
      throw new ValidationException("Un compte existe déjà sur cet ordinateur");
    }
    return recovery.displayCode();
  }

  public void changePassword(String email, char[] currentPassword, char[] newPassword) {
    if (!authenticate(email, currentPassword)) {
      throw new ValidationException("Mot de passe actuel incorrect");
    }
    validatePassword(newPassword);
    String salt = hasher.createSalt();
    char[] copy = newPassword.clone();
    String hash;
    try {
      hash = hasher.hash(copy, salt);
    } finally {
      Arrays.fill(copy, '\0');
    }
    if (!withDao(dao -> dao.updatePassword(email, hash, salt, PasswordHasher.ITERATIONS))) {
      throw new IllegalStateException("Cannot change local password");
    }
  }

  /**
   * Réinitialise le mot de passe à l'aide du code de récupération remis à l'inscription. Le code
   * est à usage unique : un nouveau code est généré et renvoyé.
   *
   * @return le nouveau code de récupération, à afficher une seule fois
   */
  public String resetPassword(String email, String recoveryCode, char[] newPassword) {
    validateEmail(email);
    validatePassword(newPassword);
    SecurityState account = verifyRecoveryCode(email, recoveryCode);
    String salt = hasher.createSalt();
    char[] copy = newPassword.clone();
    String hash;
    try {
      hash = hasher.hash(copy, salt);
    } finally {
      Arrays.fill(copy, '\0');
    }
    RecoveryMaterial next = newRecoveryMaterial();
    if (!withDao(
        dao ->
            dao.resetPassword(
                email,
                hash,
                salt,
                PasswordHasher.ITERATIONS,
                next.hash(),
                next.salt(),
                account.recoveryHash()))) {
      throw new ValidationException(INVALID_RECOVERY);
    }
    return next.displayCode();
  }

  /**
   * Génère un nouveau code de récupération (comptes créés avant l'introduction du code, ou code
   * perdu). Exige le mot de passe actuel.
   */
  public String regenerateRecoveryCode(String email, char[] currentPassword) {
    if (!authenticate(email, currentPassword)) {
      throw new ValidationException("Mot de passe actuel incorrect");
    }
    RecoveryMaterial recovery = newRecoveryMaterial();
    if (!withDao(dao -> dao.updateRecoveryCode(email, recovery.hash(), recovery.salt()))) {
      throw new IllegalStateException("Cannot store recovery code");
    }
    return recovery.displayCode();
  }

  private void validateRegistration(String name, String email, String career, char[] password) {
    if (name == null || name.isBlank() || name.trim().length() > 100) {
      throw new ValidationException("Le nom doit contenir entre 1 et 100 caractères");
    }
    validateEmail(email);
    if (career != null && career.length() > 10_000) {
      throw new ValidationException("Objectif professionnel trop long");
    }
    validatePassword(password);
  }

  private void validateEmail(String email) {
    if (email == null || !EMAIL.matcher(email.trim()).matches()) {
      throw new ValidationException("Adresse électronique invalide");
    }
  }

  private void validatePassword(char[] password) {
    if (password == null
        || password.length < 12
        || password.length > 128
        || !contains(password, Character::isUpperCase)
        || !contains(password, Character::isLowerCase)
        || !contains(password, Character::isDigit)
        || !contains(password, character -> !Character.isLetterOrDigit(character))) {
      throw new ValidationException(
          "Le mot de passe doit contenir 12 caractères minimum, une majuscule, "
              + "une minuscule, un chiffre et un symbole");
    }
  }

  private boolean contains(char[] password, java.util.function.Predicate<Character> predicate) {
    for (char character : password) if (predicate.test(character)) return true;
    return false;
  }

  private void recordFailedAttempt(String email) {
    LocalDateTime now = LocalDateTime.now();
    withDao(
        dao -> {
          dao.recordFailedAttempt(
              email,
              lockUntil(now, 5),
              lockUntil(now, 6),
              lockUntil(now, 7),
              lockUntil(now, 8),
              lockUntil(now, 9));
          return null;
        });
  }

  private String lockUntil(LocalDateTime now, int attempts) {
    return AuthDaoJdbc.formatTimestamp(now.plusMinutes(lockMinutes(attempts)));
  }

  static long lockMinutes(int failedAttempts) {
    int exponent = Math.max(0, Math.min(failedAttempts - MAX_FAILED_ATTEMPTS, 4));
    return Math.min(MAX_LOCK_MINUTES, BASE_LOCK_MINUTES << exponent);
  }

  private static boolean isLocked(String lockedUntil) {
    return AuthDaoJdbc.isLockedAt(lockedUntil, LocalDateTime.now());
  }

  /** Ré-hache avec le coût actuel un mot de passe vérifié avec un ancien nombre d'itérations. */
  private void upgradePasswordHash(String email, char[] password) {
    String salt = hasher.createSalt();
    char[] copy = password.clone();
    String hash;
    try {
      hash = hasher.hash(copy, salt);
    } finally {
      Arrays.fill(copy, '\0');
    }
    withDao(
        dao -> {
          dao.upgradePasswordHash(email, hash, salt, PasswordHasher.ITERATIONS);
          return null;
        });
  }

  private SecurityState verifyRecoveryCode(String email, String recoveryCode) {
    SecurityState account =
        withDao(dao -> dao.findSecurityState(email))
            .orElseThrow(() -> new ValidationException(INVALID_RECOVERY));
    if (account.recoveryHash() == null
        || account.recoveryHash().isEmpty()
        || isLocked(account.lockedUntil())) {
      throw new ValidationException(INVALID_RECOVERY);
    }
    char[] normalized = RecoveryCode.normalize(recoveryCode);
    boolean matches;
    try {
      matches = hasher.matches(normalized, account.recoverySalt(), account.recoveryHash());
    } finally {
      Arrays.fill(normalized, '\0');
    }
    if (!matches) {
      recordFailedAttempt(email);
      throw new ValidationException(INVALID_RECOVERY);
    }
    return account;
  }

  private RecoveryMaterial newRecoveryMaterial() {
    String code = RecoveryCode.generate(secureRandom);
    String salt = hasher.createSalt();
    char[] normalized = RecoveryCode.normalize(code);
    String hash;
    try {
      hash = hasher.hash(normalized, salt);
    } finally {
      Arrays.fill(normalized, '\0');
    }
    return new RecoveryMaterial(code, hash, salt);
  }

  private String newToken() {
    byte[] tokenBytes = new byte[32];
    secureRandom.nextBytes(tokenBytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
  }

  private String hashToken(String token) {
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256")
              .digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
      return java.util.HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 is unavailable", exception);
    }
  }

  private <T> T withDao(Function<AuthDaoJdbc, T> operation) {
    if (borrowedConnection != null) return operation.apply(new AuthDaoJdbc(borrowedConnection));
    try (java.sql.Connection connection = connectionProvider.openConnection()) {
      return operation.apply(new AuthDaoJdbc(connection));
    } catch (java.sql.SQLException exception) {
      throw new IllegalStateException("Cannot access the local account database", exception);
    }
  }

  private record RecoveryMaterial(String displayCode, String hash, String salt) {}
}
