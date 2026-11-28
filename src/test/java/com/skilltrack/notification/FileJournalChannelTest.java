package com.skilltrack.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileJournalChannelTest {
  @TempDir Path tempDirectory;

  @Test
  void createsParentDirectoriesAndEscapesLineBreaks() throws Exception {
    Path journal = tempDirectory.resolve("nested/notifications.log");
    FileJournalChannel channel = new FileJournalChannel(journal);

    assertThat(channel.send("Rappel\nseconde ligne")).isTrue();
    assertThat(Files.readString(journal)).contains("Rappel\\nseconde ligne");
    assertThat(Files.readAllLines(journal)).hasSize(1);
  }
}
