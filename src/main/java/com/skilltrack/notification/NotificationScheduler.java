package com.skilltrack.notification;

import com.skilltrack.service.NotificationService;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Background cycle of the session: at each period it creates the notifications that became due for
 * the active profile (deadline reminders, weekly recap), sends the new ones on the external
 * channels and counts the unread ones. Runs on its own thread, never on the Swing thread.
 *
 * <p>{@link #start()} after sign-in, {@link #stop()} at sign-out, {@link #close()} before the
 * database is closed: once stopped, no cycle touches the database and no result is reported.
 */
public final class NotificationScheduler implements AutoCloseable {
  private static final Logger LOGGER = LoggerFactory.getLogger(NotificationScheduler.class);

  /** Receives the result of each cycle, on the scheduler thread. */
  public interface Listener {
    /**
     * Called before the cycle reads the database.
     *
     * @return a token handed back with the result, to recognise results made stale meanwhile
     */
    default long cycleStarting() {
      return 0;
    }

    void cycleCompleted(CycleResult result, long token);
  }

  /**
   * @param userId profile of the cycle
   * @param created notifications created by this cycle
   * @param failures delivery failures of the new notifications
   * @param unread unread notifications of the profile after the cycle
   */
  public record CycleResult(
      long userId,
      List<com.skilltrack.model.Notification> created,
      List<NotificationDeliveryService.DeliveryFailure> failures,
      int unread) {
    public CycleResult {
      created = List.copyOf(created);
      failures = List.copyOf(failures);
    }
  }

  private final DueNotificationGenerator generator;
  private final NotificationService notificationService;
  private final Supplier<OptionalLong> activeUser;
  private final Listener listener;
  private final Duration period;
  private final Object lock = new Object();
  private ScheduledExecutorService executor;
  private volatile long session;
  private volatile boolean running;
  private boolean failing;

  /**
   * @param activeUser profile of the session, empty when there is none or the database is closed
   */
  public NotificationScheduler(
      DueNotificationGenerator generator,
      NotificationService notificationService,
      Supplier<OptionalLong> activeUser,
      Listener listener,
      Duration period) {
    this.generator = Objects.requireNonNull(generator);
    this.notificationService = Objects.requireNonNull(notificationService);
    this.activeUser = Objects.requireNonNull(activeUser);
    this.listener = Objects.requireNonNull(listener);
    if (period.isNegative() || period.isZero())
      throw new IllegalArgumentException("period must be positive");
    this.period = period;
  }

  /** Starts the cycle (first run at once), for the profile signed in now. No effect if running. */
  public void start() {
    synchronized (lock) {
      if (running) return;
      long started = ++session;
      executor =
          Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "skilltrack-notifications");
            thread.setDaemon(true);
            return thread;
          });
      running = true;
      executor.scheduleWithFixedDelay(
          () -> runCycle(started), 0, period.toMillis(), TimeUnit.MILLISECONDS);
    }
  }

  /**
   * Stops the cycle without waiting. A cycle in progress is not interrupted, so that the
   * notifications it is creating are still sent once; it reports nothing.
   */
  public void stop() {
    stopAndWait(Duration.ZERO);
  }

  /**
   * Stops the cycle and waits up to {@code timeout} for a cycle in progress to end.
   *
   * @return whether the scheduler thread has ended
   */
  public boolean stopAndWait(Duration timeout) {
    ScheduledExecutorService stopped;
    synchronized (lock) {
      running = false;
      session++;
      stopped = executor;
      executor = null;
    }
    if (stopped == null) return true;
    // Periodic runs are cancelled; a run in progress finishes (see isCurrent between steps).
    stopped.shutdown();
    if (timeout.isZero()) return stopped.isTerminated();
    try {
      return stopped.awaitTermination(timeout.toMillis(), TimeUnit.MILLISECONDS);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      return stopped.isTerminated();
    }
  }

  public boolean isRunning() {
    return running;
  }

  /** Stops the cycle and waits for it to end, so that the database can be closed afterwards. */
  @Override
  public void close() {
    if (!stopAndWait(Duration.ofSeconds(10))) {
      LOGGER.warn("The notification cycle did not end within 10 seconds");
    }
  }

  /** Runs one cycle now on the calling thread, for the current session. Used by tests. */
  public void runCycleNow() {
    runCycle(session);
  }

  private void runCycle(long cycleSession) {
    if (!isCurrent(cycleSession)) return;
    try {
      long token = listener.cycleStarting();
      OptionalLong userId = activeUser.get();
      if (userId.isEmpty() || !isCurrent(cycleSession)) return;
      DueNotificationGenerator.Result generated = generator.generate(userId.getAsLong());
      logDeliveryFailures(generated);
      if (!isCurrent(cycleSession)) return;
      int unread = notificationService.countUnread(userId.getAsLong());
      if (!isCurrent(cycleSession)) return;
      recovered();
      listener.cycleCompleted(
          new CycleResult(userId.getAsLong(), generated.created(), generated.failures(), unread),
          token);
    } catch (RuntimeException exception) {
      if (!isCurrent(cycleSession)) return;
      failed(exception);
    }
  }

  private boolean isCurrent(long cycleSession) {
    return running && session == cycleSession;
  }

  private void logDeliveryFailures(DueNotificationGenerator.Result generated) {
    for (NotificationDeliveryService.DeliveryFailure failure : generated.failures()) {
      LOGGER.warn("Notification delivery failed on {}: {}", failure.channel(), failure.message());
    }
  }

  /** The first failure of a series is logged with its cause, the next ones only at debug level. */
  private void failed(RuntimeException exception) {
    synchronized (lock) {
      if (!failing) {
        failing = true;
        LOGGER.warn("Notification cycle failed; it will be retried", exception);
        return;
      }
    }
    LOGGER.debug("Notification cycle failed again", exception);
  }

  private void recovered() {
    synchronized (lock) {
      if (!failing) return;
      failing = false;
    }
    LOGGER.info("Notification cycle working again");
  }
}
