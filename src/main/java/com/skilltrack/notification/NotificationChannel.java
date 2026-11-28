package com.skilltrack.notification;

public interface NotificationChannel {
  String name();

  boolean send(String message) throws Exception;
}
