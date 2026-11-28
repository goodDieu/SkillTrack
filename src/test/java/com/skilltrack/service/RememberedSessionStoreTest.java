package com.skilltrack.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RememberedSessionStoreTest {
  @TempDir Path tempDirectory;

  @Test
  void persistsTokenInOwnerOnlyFileAndCanClearIt() throws Exception {
    Path directory = tempDirectory.resolve("settings");
    RememberedSessionStore store = new RememberedSessionStore(directory);
    String token = "a".repeat(43);

    store.save(token);

    Path tokenFile = directory.resolve("remembered-session.token");
    assertThat(store.load()).isEqualTo(token);
    if (Files.getFileStore(tokenFile).supportsFileAttributeView("posix")) {
      assertThat(Files.getPosixFilePermissions(tokenFile))
          .containsExactlyInAnyOrder(
              java.nio.file.attribute.PosixFilePermission.OWNER_READ,
              java.nio.file.attribute.PosixFilePermission.OWNER_WRITE);
    }

    store.clear();

    assertThat(store.load()).isNull();
  }
}
