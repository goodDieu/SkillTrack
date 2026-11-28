package com.skilltrack.service;

import com.skilltrack.config.AppPaths;
import com.skilltrack.config.PrivateFilePermissions;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class RememberedSessionStore {
  private final Path directory;
  private final Path tokenFile;

  public RememberedSessionStore() {
    this(AppPaths.dataDirectory().resolve("settings"));
  }

  RememberedSessionStore(Path directory) {
    this.directory = directory;
    this.tokenFile = directory.resolve("remembered-session.token");
  }

  public String load() throws IOException {
    if (!Files.exists(tokenFile)) return null;
    setOwnerOnlyDirectory(directory);
    setOwnerOnlyFile(tokenFile);
    String token = Files.readString(tokenFile).trim();
    if (token.isEmpty()) {
      clear();
      return null;
    }
    return token;
  }

  public void save(String token) throws IOException {
    Files.createDirectories(directory);
    setOwnerOnlyDirectory(directory);
    Path temporary = Files.createTempFile(directory, "remembered-session-", ".tmp");
    try {
      Files.writeString(temporary, token);
      setOwnerOnlyFile(temporary);
      try {
        Files.move(
            temporary,
            tokenFile,
            java.nio.file.StandardCopyOption.ATOMIC_MOVE,
            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
        Files.move(temporary, tokenFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      }
      setOwnerOnlyFile(tokenFile);
    } finally {
      Files.deleteIfExists(temporary);
    }
  }

  public void clear() throws IOException {
    Files.deleteIfExists(tokenFile);
  }

  private void setOwnerOnlyFile(Path path) throws IOException {
    PrivateFilePermissions.restrictFile(path);
  }

  private void setOwnerOnlyDirectory(Path path) throws IOException {
    PrivateFilePermissions.restrictDirectory(path);
  }
}
