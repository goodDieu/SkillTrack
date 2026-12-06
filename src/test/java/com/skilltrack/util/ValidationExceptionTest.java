package com.skilltrack.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ValidationExceptionTest {
  private static final Pattern KEY_USE =
      Pattern.compile(
          "(?:new ValidationException|ValidationException\\.localized)\\(\\s*\"([^\"]+)\"");

  @Test
  void resolvesTheKeyInFrenchAndEnglish() {
    ValidationException error = new ValidationException("validation.title.required");

    assertThat(error.key()).isEqualTo("validation.title.required");
    assertThat(error.message(Locale.FRENCH)).isEqualTo("Le titre est obligatoire");
    assertThat(error.message(Locale.ENGLISH)).isEqualTo("The title is required");
  }

  @Test
  void formatsArguments() {
    ValidationException error = new ValidationException("validation.image.read", "disque plein");

    assertThat(error.message(Locale.FRENCH)).endsWith(": disque plein");
    assertThat(error.message(Locale.ENGLISH)).endsWith(": disque plein");
  }

  @Test
  void everyKeyThrownInTheSourcesExistsInBothBundles() throws IOException {
    Set<String> used = new TreeSet<>();
    try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
      for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
        Matcher matcher = KEY_USE.matcher(Files.readString(file));
        while (matcher.find()) used.add(matcher.group(1));
      }
    }
    Properties french = bundle("messages_fr.properties");
    Properties english = bundle("messages_en.properties");

    assertThat(used).hasSizeGreaterThan(50);
    assertThat(used).allSatisfy(key -> assertThat(french).containsKey(key));
    assertThat(used).allSatisfy(key -> assertThat(english).containsKey(key));
  }

  @Test
  void noServiceThrowsAHardCodedSentence() throws IOException {
    Pattern literal = Pattern.compile("new ValidationException\\(\\s*\"([^\"]*)\"");
    try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
      for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
        Matcher matcher = literal.matcher(Files.readString(file));
        while (matcher.find())
          assertThat(matcher.group(1)).as(file.toString()).matches("[a-z]+(\\.[A-Za-z0-9]+)+");
      }
    }
  }

  private static Properties bundle(String name) throws IOException {
    Properties properties = new Properties();
    try (InputStream input = ValidationExceptionTest.class.getResourceAsStream("/" + name)) {
      properties.load(
          new java.io.InputStreamReader(input, java.nio.charset.StandardCharsets.UTF_8));
    }
    return properties;
  }
}
