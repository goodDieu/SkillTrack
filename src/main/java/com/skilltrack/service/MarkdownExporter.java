package com.skilltrack.service;

import com.skilltrack.model.Methode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class MarkdownExporter {
  public void export(Methode methode, Path destination) {
    try {
      Files.writeString(destination, render(methode), StandardCharsets.UTF_8);
    } catch (java.io.IOException exception) {
      throw new IllegalStateException("Cannot export method", exception);
    }
  }

  static String render(Methode methode) {
    StringBuilder markdown = new StringBuilder();
    markdown.append("# ").append(orEmpty(methode.nom())).append("\n\n");
    if (!isBlank(methode.description())) markdown.append(methode.description()).append("\n\n");
    if (!isBlank(methode.sources()))
      markdown.append("## Sources\n\n").append(methode.sources()).append("\n\n");
    if (!isBlank(methode.snippet())) {
      // Une clôture plus longue que toute suite de ` du snippet évite de casser le rendu.
      String fence = "`".repeat(Math.max(3, longestBacktickRun(methode.snippet()) + 1));
      markdown.append(fence).append("text\n").append(methode.snippet()).append('\n');
      markdown.append(fence).append('\n');
    }
    return markdown.toString();
  }

  private static int longestBacktickRun(String text) {
    int longest = 0;
    int current = 0;
    for (int index = 0; index < text.length(); index++) {
      current = text.charAt(index) == '`' ? current + 1 : 0;
      longest = Math.max(longest, current);
    }
    return longest;
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }

  private static String orEmpty(String value) {
    return value == null ? "" : value;
  }
}
