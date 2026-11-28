package com.skilltrack.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SecretCipherTest {
  @Test
  void roundTripsEncryptedSecret() {
    SecretCipher cipher = new SecretCipher();
    String encrypted = cipher.encrypt("master-password", "telegram-token");
    assertThat(encrypted).isNotEqualTo("telegram-token");
    assertThat(cipher.decrypt("master-password", encrypted)).isEqualTo("telegram-token");
  }
}
