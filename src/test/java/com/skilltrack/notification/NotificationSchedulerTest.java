package com.skilltrack.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.skilltrack.config.DatabaseManager;
import com.skilltrack.dao.DefiDaoJdbc;
import com.skilltrack.dao.NotificationDaoJdbc;
import com.skilltrack.dao.ObjectifDaoJdbc;
import com.skilltrack.dao.UtilisateurDaoJdbc;
import com.skilltrack.model.Notification;
import com.skilltrack.model.Objectif;
import com.skilltrack.model.ObjectifStatut;
import com.skilltrack.model.ObjectifType;
import com.skilltrack.service.DefiService;
import com.skilltrack.service.NotificationService;
import com.skilltrack.service.ObjectifService;
import com.skilltrack.service.UtilisateurService;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.OptionalLong;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Background generation of due notifications during the session. */
class NotificationSchedulerTest {
  /** Monday 7 December 2026, 9:00 (UTC). */
  private static final Instant START =
      LocalDateTime.of(2026, 12, 7, 9, 0).toInstant(ZoneOffset.UTC);

  @TempDir Path tempDirectory;
  private DatabaseManager database;
  private MutableClock clock;
  private NotificationService notifications;
  private ObjectifService objectives;
  private long userId;
  private Path journal;
  private NotificationScheduler scheduler;

  @BeforeEach
  void setUp() throws Exception {
    database = DatabaseManager.forPath(tempDirectory.resolve("skilltrack.db"));
    database.initialize();
    UtilisateurService users =
        new UtilisateurService(new UtilisateurDaoJdbc(database::openConnection));
    users.save("Awa", "awa@example.org", "Développeuse");
    userId = users.findActive().orElseThrow().id();
    clock = new MutableClock(START);
    objectives = new ObjectifService(new ObjectifDaoJdbc(database::openConnection));
    notifications =
        new NotificationService(
            new NotificationDaoJdbc(database::openConnection),
            objectives,
            new DefiService(new DefiDaoJdbc(database::openConnection)),
            clock);
    journal = tempDirectory.resolve("logs/notifications.log");
  }

  @AfterEach
  void tearDown() throws Exception {
    if (scheduler != null) scheduler.close();
    if (database != null) database.close();
  }

  @Test
  void reminderThatBecomesDueBetweenTwoCyclesIsCountedAtTheNextCycle() throws Exception {
    // Deadline in 9 days: outside the 7-day reminder window at the first cycle.
    createObjective("Certification cloud", LocalDateTime.of(2026, 12, 16, 8, 0));
    List<NotificationScheduler.CycleResult> results = new CopyOnWriteArrayList<>();
    scheduler = scheduler(results::add, Duration.ofMillis(50));

    scheduler.start();
    await(() -> !results.isEmpty());
    // First cycle: only the weekly recap of the week.
    assertThat(results.getFirst().unread()).isEqualTo(1);
    assertThat(results.getFirst().created())
        .extracting(Notification::type)
        .containsExactly("RECAP_HEBDO");

    // Two days later the deadline is 7 days away: the next cycle creates the reminder.
    int before = results.size();
    clock.advance(Duration.ofDays(2));
    await(() -> results.size() > before && results.getLast().unread() == 2);
    assertThat(
            results.stream().flatMap(result -> result.created().stream()).map(Notification::type))
        .containsExactly("RECAP_HEBDO", "ECHEANCE_OBJECTIF");

    // Following cycles create nothing more.
    int settled = results.size();
    await(() -> results.size() >= settled + 3);
    assertThat(results.subList(settled, results.size()))
        .allSatisfy(result -> {
          assertThat(result.created()).isEmpty();
          assertThat(result.unread()).isEqualTo(2);
        });
    assertThat(notifications.findAll(userId)).hasSize(2);
  }

  @Test
  void repeatedCyclesCreateAndSendEachNotificationOnce() throws Exception {
    createObjective("Portfolio", LocalDateTime.of(2026, 12, 9, 18, 30));
    scheduler = scheduler(result -> {}, Duration.ofHours(1));
    scheduler.start();

    for (int cycle = 0; cycle < 5; cycle++) {
      scheduler.runCycleNow();
      clock.advance(Duration.ofMinutes(1));
    }

    assertThat(notifications.findAll(userId))
        .extracting(Notification::type)
        .containsExactlyInAnyOrder("RECAP_HEBDO", "ECHEANCE_OBJECTIF");
    // The file journal, a real external channel, received each new notification once.
    await(() -> journalLines().size() == 2);
    assertThat(journalLines())
        .anySatisfy(line -> assertThat(line).contains("Portfolio"))
        .anySatisfy(line -> assertThat(line).contains("récapitulatif"));
  }

  @Test
  void concurrentCyclesAndScreenLoadsDoNotDuplicateOrResend() throws Exception {
    createObjective("Portfolio", LocalDateTime.of(2026, 12, 9, 18, 30));
    AtomicInteger deliveries = new AtomicInteger();
    DueNotificationGenerator generator =
        new DueNotificationGenerator(
            notifications,
            this::journalSettings,
            (message, settings) -> {
              deliveries.incrementAndGet();
              return List.of();
            });
    ExecutorService pool = Executors.newFixedThreadPool(4);
    try {
      CountDownLatch go = new CountDownLatch(1);
      List<Future<DueNotificationGenerator.Result>> runs = new java.util.ArrayList<>();
      for (int run = 0; run < 8; run++) {
        runs.add(
            pool.submit(() -> {
              go.await();
              return generator.generate(userId);
            }));
      }
      go.countDown();
      int created = 0;
      for (Future<DueNotificationGenerator.Result> run : runs) {
        created += run.get(30, TimeUnit.SECONDS).created().size();
      }
      assertThat(created).isEqualTo(2);
    } finally {
      pool.shutdownNow();
    }
    assertThat(deliveries).hasValue(2);
    assertThat(notifications.findAll(userId)).hasSize(2);
  }

  @Test
  void deletedReminderIsNotCreatedNorSentAgain() throws Exception {
    createObjective("Portfolio", LocalDateTime.of(2026, 12, 9, 18, 30));
    scheduler = scheduler(result -> {}, Duration.ofHours(1));
    scheduler.start();
    scheduler.runCycleNow();
    Notification reminder =
        notifications.findAll(userId).stream()
            .filter(notification -> "ECHEANCE_OBJECTIF".equals(notification.type()))
            .findFirst()
            .orElseThrow();

    assertThat(notifications.delete(userId, reminder.id())).isTrue();
    scheduler.runCycleNow();
    scheduler.runCycleNow();

    assertThat(notifications.findAll(userId))
        .extracting(Notification::type)
        .containsExactly("RECAP_HEBDO");
    await(() -> journalLines().size() == 2);
    Thread.sleep(100);
    assertThat(journalLines()).hasSize(2);
  }

  @Test
  void stopEndsTheCycleAndRestartResumesIt() throws Exception {
    AtomicInteger cycles = new AtomicInteger();
    AtomicInteger profileReads = new AtomicInteger();
    scheduler =
        new NotificationScheduler(
            new DueNotificationGenerator(
                notifications, this::journalSettings, new NotificationDeliveryService()::deliver),
            notifications,
            () -> {
              profileReads.incrementAndGet();
              return OptionalLong.of(userId);
            },
            (result, token) -> cycles.incrementAndGet(),
            Duration.ofMillis(20));

    scheduler.start();
    await(() -> cycles.get() >= 3);
    assertThat(schedulerThreadAlive()).isTrue();

    assertThat(scheduler.stopAndWait(Duration.ofSeconds(10))).isTrue();
    assertThat(scheduler.isRunning()).isFalse();
    int cyclesAtStop = cycles.get();
    int readsAtStop = profileReads.get();
    Thread.sleep(200);
    assertThat(cycles).hasValue(cyclesAtStop);
    assertThat(profileReads).hasValue(readsAtStop);
    await(() -> !schedulerThreadAlive());

    // Sign-in again: the cycle resumes.
    scheduler.start();
    await(() -> cycles.get() > cyclesAtStop);

    // Closing before the database: nothing runs afterwards, the database can close.
    scheduler.close();
    int readsAtClose = profileReads.get();
    database.close();
    Thread.sleep(200);
    assertThat(profileReads).hasValue(readsAtClose);
    await(() -> !schedulerThreadAlive());
  }

  @Test
  void failingCycleIsRetriedWithoutStoppingTheSchedule() throws Exception {
    AtomicInteger attempts = new AtomicInteger();
    AtomicInteger completed = new AtomicInteger();
    scheduler =
        new NotificationScheduler(
            new DueNotificationGenerator(notifications, this::journalSettings, (m, s) -> List.of()),
            notifications,
            () -> {
              if (attempts.incrementAndGet() <= 3) throw new IllegalStateException("base occupée");
              return OptionalLong.of(userId);
            },
            (result, token) -> completed.incrementAndGet(),
            Duration.ofMillis(20));

    scheduler.start();

    await(() -> completed.get() >= 1);
    assertThat(attempts.get()).isGreaterThanOrEqualTo(4);
    assertThat(scheduler.isRunning()).isTrue();
  }

  @Test
  void resultOfACycleStoppedMeanwhileIsNotReported() throws Exception {
    CountDownLatch insideCycle = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    AtomicInteger reported = new AtomicInteger();
    scheduler =
        new NotificationScheduler(
            new DueNotificationGenerator(notifications, this::journalSettings, (m, s) -> List.of()),
            notifications,
            () -> {
              insideCycle.countDown();
              try {
                release.await(10, TimeUnit.SECONDS);
              } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
              }
              return OptionalLong.of(userId);
            },
            (result, token) -> reported.incrementAndGet(),
            Duration.ofHours(1));

    scheduler.start();
    assertThat(insideCycle.await(10, TimeUnit.SECONDS)).isTrue();
    scheduler.stop();
    release.countDown();

    await(() -> !schedulerThreadAlive());
    assertThat(reported).hasValue(0);
    // Stopped before generating: nothing was created for the signed-out session.
    assertThat(notifications.findAll(userId)).isEmpty();
  }

  private NotificationScheduler scheduler(
      java.util.function.Consumer<NotificationScheduler.CycleResult> sink, Duration period) {
    return new NotificationScheduler(
        new DueNotificationGenerator(
            notifications, this::journalSettings, new NotificationDeliveryService()::deliver),
        notifications,
        () -> OptionalLong.of(userId),
        (result, token) -> sink.accept(result),
        period);
  }

  private NotificationSettings journalSettings() {
    return new NotificationSettings(
        false, "", 587, "", "", "", "", false, false, "", "", false, true, journal);
  }

  private void createObjective(String title, LocalDateTime deadline) {
    LocalDateTime now = LocalDateTime.now(clock);
    objectives.create(
        new Objectif(
            0,
            userId,
            title,
            "",
            ObjectifType.COURT_TERME,
            now.toLocalDate().minusDays(1),
            deadline,
            ObjectifStatut.EN_COURS,
            3,
            null,
            now,
            now));
  }

  private List<String> journalLines() throws Exception {
    if (!Files.exists(journal)) return List.of();
    return Files.readAllLines(journal, StandardCharsets.UTF_8);
  }

  private static boolean schedulerThreadAlive() {
    return Thread.getAllStackTraces().keySet().stream()
        .anyMatch(
            thread -> "skilltrack-notifications".equals(thread.getName()) && thread.isAlive());
  }

  private static void await(ThrowingCondition condition) throws Exception {
    long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
    while (!condition.met() && System.nanoTime() < deadline) Thread.sleep(10);
    assertThat(condition.met()).as("condition met within 20 s").isTrue();
  }

  @FunctionalInterface
  private interface ThrowingCondition {
    boolean met() throws Exception;
  }

  /** Clock moved forward by the test between two cycles. */
  private static final class MutableClock extends Clock {
    private volatile Instant now;

    MutableClock(Instant start) {
      now = start;
    }

    void advance(Duration duration) {
      now = now.plus(duration);
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return now;
    }
  }
}
