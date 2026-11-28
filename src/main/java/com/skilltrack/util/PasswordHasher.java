package com.skilltrack.util;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;

/** PBKDF2 password hashing for the local account. Secrets are never stored in plain text. */
public final class PasswordHasher {
  public static final int ITERATIONS = 210_000;
  public static final int KEY_LENGTH = 256;
  private static final int SALT_LENGTH = 16;
  private final SecureRandom random = new SecureRandom();

  public String createSalt() {
    byte[] salt = new byte[SALT_LENGTH];
    random.nextBytes(salt);
    return Base64.getEncoder().encodeToString(salt);
  }

  public String hash(char[] password, String encodedSalt) {
    return hash(password, encodedSalt, ITERATIONS);
  }

  /** Hache avec un nombre d'itérations explicite (celui stocké avec le hash à vérifier). */
  public String hash(char[] password, String encodedSalt, int iterations) {
    try {
      byte[] salt = Base64.getDecoder().decode(encodedSalt);
      javax.crypto.spec.PBEKeySpec spec =
          new javax.crypto.spec.PBEKeySpec(password, salt, iterations, KEY_LENGTH);
      byte[] hash =
          SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
      Arrays.fill(password, '\0');
      spec.clearPassword();
      return Base64.getEncoder().encodeToString(hash);
    } catch (java.security.GeneralSecurityException exception) {
      throw new IllegalStateException("Cannot hash account password", exception);
    }
  }

  public boolean matches(char[] password, String encodedSalt, String encodedHash) {
    return matches(password, encodedSalt, encodedHash, ITERATIONS);
  }

  public boolean matches(char[] password, String encodedSalt, String encodedHash, int iterations) {
    if (encodedSalt == null || encodedHash == null) return false;
    String actual = hash(password.clone(), encodedSalt, iterations);
    String expected = encodedHash;
    return java.security.MessageDigest.isEqual(
        actual.getBytes(StandardCharsets.UTF_8), expected.getBytes(StandardCharsets.UTF_8));
  }
}
