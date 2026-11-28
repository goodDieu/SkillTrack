package com.skilltrack.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.EnumSet;

public final class PrivateFilePermissions {
  private static final EnumSet<PosixFilePermission> OWNER_FILE =
      EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);
  private static final EnumSet<PosixFilePermission> OWNER_DIRECTORY =
      EnumSet.of(
          PosixFilePermission.OWNER_READ,
          PosixFilePermission.OWNER_WRITE,
          PosixFilePermission.OWNER_EXECUTE);

  private PrivateFilePermissions() {}

  public static void restrictFile(Path path) throws IOException {
    restrict(path, OWNER_FILE, false);
  }

  public static void restrictDirectory(Path path) throws IOException {
    restrict(path, OWNER_DIRECTORY, true);
  }

  private static void restrict(
      Path path, EnumSet<PosixFilePermission> permissions, boolean directory) throws IOException {
    if (Files.getFileStore(path).supportsFileAttributeView("posix")) {
      Files.setPosixFilePermissions(path, permissions);
      return;
    }

    if (System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT).contains("win")) {
      return;
    }

    java.io.File file = path.toFile();
    file.setReadable(false, false);
    file.setWritable(false, false);
    if (directory) file.setExecutable(false, false);
    if (!file.setReadable(true, true)
        || !file.setWritable(true, true)
        || (directory && !file.setExecutable(true, true))) {
      throw new IOException("Cannot restrict private application file permissions.");
    }
  }
}
