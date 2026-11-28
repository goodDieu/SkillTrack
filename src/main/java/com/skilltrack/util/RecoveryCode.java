package com.skilltrack.util;

import java.security.SecureRandom;
import java.util.Locale;

/**
 * Code de récupération à usage unique (100 bits d'entropie) affiché une seule fois à l'utilisateur.
 * L'alphabet exclut les caractères ambigus (0/O, 1/I) pour faciliter la copie à la main.
 */
public final class RecoveryCode {
  private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // 32 symboles
  private static final int GROUPS = 5;
  private static final int GROUP_LENGTH = 4;

  private RecoveryCode() {}

  /** Génère un code au format XXXX-XXXX-XXXX-XXXX-XXXX. */
  public static String generate(SecureRandom random) {
    StringBuilder code = new StringBuilder(GROUPS * (GROUP_LENGTH + 1));
    for (int group = 0; group < GROUPS; group++) {
      if (group > 0) code.append('-');
      for (int index = 0; index < GROUP_LENGTH; index++) {
        code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
      }
    }
    return code.toString();
  }

  /** Retire espaces et tirets et passe en majuscules, pour tolérer la saisie utilisateur. */
  public static char[] normalize(String input) {
    if (input == null) return new char[0];
    StringBuilder normalized = new StringBuilder(input.length());
    for (char character : input.toUpperCase(Locale.ROOT).toCharArray()) {
      if (character != '-' && !Character.isWhitespace(character)) normalized.append(character);
    }
    return normalized.toString().toCharArray();
  }
}
