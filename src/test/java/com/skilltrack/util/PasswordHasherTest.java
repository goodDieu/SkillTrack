package com.skilltrack.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordHasherTest {
  @Test
  void hashesAndVerifiesPassword() {
    PasswordHasher hasher = new PasswordHasher();
    String salt = hasher.createSalt();
    char[] password = "StrongPassword1!".toCharArray();
    String hash = hasher.hash(password.clone(), salt);

    assertThat(hash).isNotBlank();
    assertThat(hash).isNotEqualTo("StrongPassword1!");
    assertThat(hasher.matches("StrongPassword1!".toCharArray(), salt, hash)).isTrue();
    assertThat(hasher.matches("DifferentPassword1!".toCharArray(), salt, hash)).isFalse();
  }

  @Test
  void verifiesWithTheIterationCountStoredAlongsideTheHash() {
    PasswordHasher hasher = new PasswordHasher();
    String salt = hasher.createSalt();
    String legacyHash = hasher.hash("StrongPassword1!".toCharArray(), salt, 100_000);

    assertThat(hasher.matches("StrongPassword1!".toCharArray(), salt, legacyHash, 100_000))
        .isTrue();
    assertThat(hasher.matches("StrongPassword1!".toCharArray(), salt, legacyHash)).isFalse();
  }
}
