package com.skilltrack.dao;

import com.skilltrack.model.Notification;
import java.util.List;
import java.util.Optional;

public interface NotificationDao {
  Notification create(Notification notification);

  Optional<Notification> createWeeklyRecapIfAbsent(Notification notification);

  List<Notification> findAllForUser(long userId);

  boolean exists(long userId, String type, String referenceType, long referenceId);

  /** Number of notifications of {@code userId} that are not read yet. */
  int countUnread(long userId);

  boolean markRead(long userId, long id);

  int markAllRead(long userId);

  boolean delete(long userId, long id);
}
