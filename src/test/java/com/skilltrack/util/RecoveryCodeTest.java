package com.skilltrack.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.SecureRandom;
import org.junit.jupiter.api.Test;

class RecoveryCodeTest {
  @Test
  void generatesReadableGroupedCodesWithoutAmbiguousCharacters() {
    String code = RecoveryCode.generate(new SecureRandom());

    assertThat(code).matches("([A-HJ-NP-Z2-9]{4}-){4}[A-HJ-NP-Z2-9]{4}");
  }

  @Test
  void normalizationIgnoresCaseSeparatorsAndWhitespace() {
    assertThat(new String(RecoveryCode.normalize(" abcd-efgh jkmn "))).isEqualTo("ABCDEFGHJKMN");
    assertThat(RecoveryCode.normalize(null)).isEmpty();
  }
}
