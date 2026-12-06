package com.skilltrack.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * A reading programme loaded from a JSON pack in {@code /packs}. Packs hold only
 * <em>references</em> (book and chapter, or Juz' and verse bounds), never scripture text.
 *
 * <p>A pack is either chapter-based ({@code units}: split evenly across {@code durationDays}) or
 * explicit ({@code days}: one reference per day).
 */
public final class ReadingPlan {
  private static final Pattern PACK_ID = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");
  private static final ObjectMapper MAPPER = new ObjectMapper();

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Unit(String label, int chapters) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Day(String label, String ref) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Pack(String id, int durationDays, List<Unit> units, List<Day> days) {}

  private final Pack pack;
  private final int totalChapters;

  public ReadingPlan(Pack pack) {
    if (pack == null || pack.id() == null || !PACK_ID.matcher(pack.id()).matches())
      throw new IllegalArgumentException("Invalid pack id");
    boolean hasUnits = pack.units() != null && !pack.units().isEmpty();
    boolean hasDays = pack.days() != null && !pack.days().isEmpty();
    if (hasUnits == hasDays)
      throw new IllegalArgumentException("A pack needs either units or days, not both");
    if (hasDays && pack.days().size() != pack.durationDays())
      throw new IllegalArgumentException("Pack days must match durationDays");
    int total = 0;
    if (hasUnits) {
      for (Unit unit : pack.units()) {
        if (unit.label() == null || unit.label().isBlank() || unit.chapters() < 1)
          throw new IllegalArgumentException("Invalid pack unit");
        total += unit.chapters();
      }
      if (pack.durationDays() < 1 || pack.durationDays() > total)
        throw new IllegalArgumentException("durationDays must be between 1 and total chapters");
    }
    this.pack = pack;
    this.totalChapters = total;
  }

  /** Loads a bundled pack. The id is validated before touching the classpath. */
  public static ReadingPlan load(String packId) {
    if (packId == null || !PACK_ID.matcher(packId).matches())
      throw new IllegalArgumentException("Invalid pack id");
    try (InputStream stream = ReadingPlan.class.getResourceAsStream("/packs/" + packId + ".json")) {
      if (stream == null) throw new IllegalArgumentException("Unknown pack: " + packId);
      ReadingPlan plan = new ReadingPlan(MAPPER.readValue(stream, Pack.class));
      if (!plan.id().equals(packId))
        throw new IllegalArgumentException("Pack id does not match its file name");
      return plan;
    } catch (IOException exception) {
      throw new IllegalStateException("Unable to read pack " + packId, exception);
    }
  }

  public String id() {
    return pack.id();
  }

  public int durationDays() {
    return pack.durationDays();
  }

  /** Total chapters for chapter-based packs, 0 for explicit packs. */
  public int totalChapters() {
    return totalChapters;
  }

  /** Human-readable reference for a 1-based day, e.g. {@code Matthieu 20–28 ; Marc 1–3}. */
  public String readingForDay(int day) {
    if (day < 1 || day > durationDays()) throw new IllegalArgumentException("Day out of range");
    if (pack.days() != null && !pack.days().isEmpty()) {
      Day entry = pack.days().get(day - 1);
      return entry.ref() == null || entry.ref().isBlank()
          ? entry.label()
          : entry.label() + " (" + entry.ref() + ")";
    }
    int from = (int) ((long) (day - 1) * totalChapters / durationDays());
    int to = (int) ((long) day * totalChapters / durationDays());
    return describe(from, to);
  }

  /** Number of chapters assigned to a day (chapter-based packs only). */
  public int chaptersForDay(int day) {
    if (totalChapters == 0) return 0;
    int from = (int) ((long) (day - 1) * totalChapters / durationDays());
    int to = (int) ((long) day * totalChapters / durationDays());
    return to - from;
  }

  private String describe(int from, int to) {
    List<String> segments = new ArrayList<>();
    int offset = 0;
    for (Unit unit : pack.units()) {
      int start = Math.max(from, offset);
      int end = Math.min(to, offset + unit.chapters());
      if (start < end) {
        int first = start - offset + 1;
        int last = end - offset;
        segments.add(
            first == last ? unit.label() + " " + first : unit.label() + " " + first + "–" + last);
      }
      offset += unit.chapters();
    }
    return String.join(" ; ", segments);
  }

  /**
   * The day to read now. Missed days are carried over, not lost: it is the first day that is not
   * done yet (capped at the last day).
   */
  public int currentDay(Set<Integer> doneDays) {
    for (int day = 1; day <= durationDays(); day++) {
      if (!doneDays.contains(day)) return day;
    }
    return durationDays();
  }

  public boolean isComplete(Set<Integer> doneDays) {
    for (int day = 1; day <= durationDays(); day++) {
      if (!doneDays.contains(day)) return false;
    }
    return true;
  }

  /** Calendar day number of {@code today} (1 on the start date), never below 1. */
  public static int calendarDay(LocalDate start, LocalDate today) {
    return (int) Math.max(1, ChronoUnit.DAYS.between(start, today) + 1);
  }

  /** How many days the reader is behind the original calendar. */
  public int daysBehind(LocalDate start, LocalDate today, Set<Integer> doneDays) {
    if (isComplete(doneDays)) return 0;
    int expected = Math.min(durationDays(), calendarDay(start, today));
    return Math.max(0, expected - currentDay(doneDays));
  }
}
