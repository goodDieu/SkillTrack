package com.skilltrack.notification;

import java.util.ArrayList;
import java.util.List;

public final class NotificationDeliveryService {
  private final SystemTrayChannel trayChannel = new SystemTrayChannel();

  public List<DeliveryFailure> deliver(String message, NotificationSettings settings) {
    List<DeliveryFailure> failures = new ArrayList<>();
    if (settings.emailEnabled()) {
      send(
          new EmailChannel(
              settings.smtpHost(),
              settings.smtpPort(),
              settings.smtpUsername(),
              settings.smtpPassword(),
              settings.emailSender(),
              settings.emailRecipient(),
              settings.smtpSsl()),
          message,
          failures);
    }
    if (settings.telegramEnabled()) {
      send(
          new TelegramChannel(settings.telegramToken(), settings.telegramChatId()),
          message,
          failures);
    }
    if (settings.trayEnabled()) send(trayChannel, message, failures);
    if (settings.journalEnabled()) {
      send(new FileJournalChannel(settings.journalPath()), message, failures);
    }
    return List.copyOf(failures);
  }

  private void send(NotificationChannel channel, String message, List<DeliveryFailure> failures) {
    try {
      if (!channel.send(message)) {
        failures.add(new DeliveryFailure(channel.name(), "Le canal a refusé la notification."));
      }
    } catch (Exception exception) {
      failures.add(
          new DeliveryFailure(
              channel.name(), "Échec d’envoi (" + exception.getClass().getSimpleName() + ")."));
    }
  }

  public record DeliveryFailure(String channel, String message) {}
}
