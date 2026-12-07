package com.skilltrack.dao;

import com.skilltrack.model.Notification;
import java.util.List;
import java.util.Optional;

public interface NotificationDao {
  Notification create(Notification notification);

  Optional<Notification> createWeeklyRecapIfAbsent(Notification notification);

  /**
   * Creates a generated notification (deadline reminder, weekly recap) only if none was ever
   * emitted for its profile, type and reference, even one deleted since. The check and the
   * insertion are one transaction guarded by the database, so concurrent callers create it once.
   *
   * @return the created notification, empty when it had already been emitted
   */
  Optional<Notification> createOnce(Notification notification);

  /** Whether a generated notification was already emitted for this reference. */
  boolean wasEmitted(long userId, String type, String referenceType, long referenceId);

  List<Notification> findAllForUser(long userId);

  boolean exists(long userId, String type, String referenceType, long referenceId);

  /** Number of notifications of {@code userId} that are not read yet. */
  int countUnread(long userId);

  boolean markRead(long userId, long id);

  int markAllRead(long userId);

  boolean delete(long userId, long id);
}
