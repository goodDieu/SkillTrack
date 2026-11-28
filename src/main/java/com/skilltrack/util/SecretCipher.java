package com.skilltrack.util;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

public final class SecretCipher {
  private static final int ITERATIONS = 100_000;
  private static final int KEY_LENGTH = 256;
  private static final int GCM_TAG_BITS = 128;
  private static final int IV_LENGTH = 12;
  private static final int SALT_LENGTH = 16;
  private final SecureRandom random = new SecureRandom();

  public String encrypt(String password, String plaintext) {
    try {
      byte[] salt = randomBytes(SALT_LENGTH);
      byte[] iv = randomBytes(IV_LENGTH);
      SecretKey key = derive(password, salt);
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
      byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
      ByteBuffer buffer = ByteBuffer.allocate(SALT_LENGTH + IV_LENGTH + encrypted.length);
      buffer.put(salt).put(iv).put(encrypted);
      return Base64.getEncoder().encodeToString(buffer.array());
    } catch (Exception exception) {
      throw new IllegalStateException("Cannot encrypt secret", exception);
    }
  }

  public String decrypt(String password, String encoded) {
    try {
      byte[] bytes = Base64.getDecoder().decode(encoded);
      byte[] salt = new byte[SALT_LENGTH];
      byte[] iv = new byte[IV_LENGTH];
      ByteBuffer buffer = ByteBuffer.wrap(bytes);
      buffer.get(salt);
      buffer.get(iv);
      byte[] encrypted = new byte[buffer.remaining()];
      buffer.get(encrypted);
      SecretKey key = derive(password, salt);
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
      return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
    } catch (Exception exception) {
      throw new IllegalStateException("Cannot decrypt secret", exception);
    }
  }

  private SecretKey derive(String password, byte[] salt) throws Exception {
    PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH);
    byte[] bytes =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
    spec.clearPassword();
    return new SecretKeySpec(bytes, "AES");
  }

  private byte[] randomBytes(int length) {
    byte[] value = new byte[length];
    random.nextBytes(value);
    return value;
  }
}
