package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.model.Methode;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MarkdownExporterTest {
  @Test
  void rendersMissingDescriptionWithoutTheWordNull() {
    assertThat(MarkdownExporter.render(method("Binary search", null, null, null)))
        .isEqualTo("# Binary search\n\n");
  }

  @Test
  void usesALongerFenceWhenTheSnippetContainsBackticks() {
    String markdown =
        MarkdownExporter.render(method("Fences", "desc", null, "```java\nint x;\n```"));

    assertThat(markdown).contains("````text\n```java\nint x;\n```\n````\n");
  }

  private static Methode method(String name, String description, String sources, String snippet) {
    LocalDateTime now = LocalDateTime.now();
    return new Methode(
        1, 1, Optional.empty(), name, description, snippet, sources, false, now, now);
  }
}
