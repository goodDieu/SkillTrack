package com.skilltrack.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NotificationDeliveryServiceTest {
  @TempDir Path tempDirectory;

  @Test
  void onlySendsThroughEnabledChannels() throws Exception {
    Path journal = tempDirectory.resolve("notifications.log");
    NotificationSettings settings =
        new NotificationSettings(
            false, "", 587, "", "", "", "", false, false, "", "", false, true, journal);

    var failures = new NotificationDeliveryService().deliver("Échéance proche", settings);

    assertThat(failures).isEmpty();
    assertThat(Files.readString(journal)).contains("Échéance proche");
  }
}
