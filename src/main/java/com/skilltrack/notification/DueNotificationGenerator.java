package com.skilltrack.notification;

import com.skilltrack.model.Notification;
import com.skilltrack.service.NotificationService;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Creates the notifications that are due for a profile and sends each new one on the external
 * channels (email, Telegram, system tray, file journal). Shared by the Notifications screen and the
 * background cycle: a notification is created once, so it is sent once, whichever runs first.
 */
public final class DueNotificationGenerator {
  /** Source of the delivery settings, read again for each batch of new notifications. */
  @FunctionalInterface
  public interface SettingsSource {
    NotificationSettings load() throws Exception;
  }

  /** Sends one message on the enabled channels and returns the failures. */
  @FunctionalInterface
  public interface Deliverer {
    List<NotificationDeliveryService.DeliveryFailure> deliver(
        String message, NotificationSettings settings);
  }

  /** Channel name of a failure to read the delivery settings. */
  public static final String SETTINGS_FAILURE = "SETTINGS";

  private final NotificationService notificationService;
  private final SettingsSource settingsSource;
  private final Deliverer deliverer;

  public DueNotificationGenerator(NotificationService notificationService) {
    this(
        notificationService,
        new NotificationSettingsStore()::load,
        new NotificationDeliveryService()::deliver);
  }

  public DueNotificationGenerator(
      NotificationService notificationService, SettingsSource settingsSource, Deliverer deliverer) {
    this.notificationService = Objects.requireNonNull(notificationService);
    this.settingsSource = Objects.requireNonNull(settingsSource);
    this.deliverer = Objects.requireNonNull(deliverer);
  }

  public Result generate(long userId) {
    List<Notification> created = notificationService.createDueNotifications(userId);
    if (created.isEmpty()) return new Result(List.of(), List.of());
    List<NotificationDeliveryService.DeliveryFailure> failures = new ArrayList<>();
    try {
      NotificationSettings settings = settingsSource.load();
      for (Notification notification : created) {
        failures.addAll(deliverer.deliver(notification.message(), settings));
      }
    } catch (Exception exception) {
      String message =
          exception.getMessage() == null || exception.getMessage().isBlank()
              ? exception.getClass().getSimpleName()
              : exception.getMessage();
      failures.add(new NotificationDeliveryService.DeliveryFailure(SETTINGS_FAILURE, message));
    }
    return new Result(created, failures);
  }

  /**
   * @param created notifications created by this call, each sent once
   * @param failures delivery failures on the external channels
   */
  public record Result(
      List<Notification> created, List<NotificationDeliveryService.DeliveryFailure> failures) {
    public Result {
      created = List.copyOf(created);
      failures = List.copyOf(failures);
    }
  }
}
