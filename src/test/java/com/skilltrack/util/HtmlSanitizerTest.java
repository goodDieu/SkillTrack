package com.skilltrack.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HtmlSanitizerTest {
  @Test
  void escapesUserHtml() {
    assertThat(HtmlSanitizer.escape("<script>\"x\" & y"))
        .isEqualTo("&lt;script&gt;&quot;x&quot; &amp; y");
  }
}
