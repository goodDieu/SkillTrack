package com.skilltrack.util;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Supplier;

/**
 * Input the user can correct. The exception carries a message key from the {@code messages} bundles
 * and its arguments, not a sentence: {@link #getMessage()} resolves the key in the interface
 * language, so services stay free of hard-coded text and the same error reads in French or English.
 * The interface registers its language with {@link #useLocale(Supplier)}; until then messages are
 * resolved in French, the default language.
 */
public class ValidationException extends RuntimeException {
  private static final String BUNDLE = "messages";
  private static volatile Supplier<Locale> locale = () -> Locale.FRENCH;

  private final String key;
  private final transient Object[] arguments;

  /**
   * @param key a key of the {@code messages} bundles, for example {@code validation.title.required}
   * @param arguments values for the placeholders of that message
   */
  public ValidationException(String key, Object... arguments) {
    super(key);
    this.key = Objects.requireNonNull(key);
    this.arguments = arguments == null ? new Object[0] : arguments.clone();
  }

  /** Sets where the interface language comes from. */
  public static void useLocale(Supplier<Locale> source) {
    locale = Objects.requireNonNull(source);
  }

  /**
   * {@code key} resolved in the interface language, for errors that keep another exception type (an
   * {@link IllegalArgumentException} expected by callers, for example).
   */
  public static String localized(String key, Object... arguments) {
    return new ValidationException(key, arguments).getMessage();
  }

  /** The message key, stable across languages: forms use it to outline the field concerned. */
  public String key() {
    return key;
  }

  public Object[] arguments() {
    return arguments.clone();
  }

  /** The message in the interface language. */
  @Override
  public String getMessage() {
    return message(locale.get());
  }

  @Override
  public String getLocalizedMessage() {
    return getMessage();
  }

  /** The message in {@code target}; the key itself when no bundle defines it. */
  public String message(Locale target) {
    try {
      String pattern = ResourceBundle.getBundle(BUNDLE, target).getString(key);
      return new MessageFormat(pattern, target).format(arguments);
    } catch (MissingResourceException exception) {
      return key;
    }
  }
}
