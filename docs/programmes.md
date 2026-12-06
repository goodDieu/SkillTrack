# Programmes personnalisés

## What it is

A programme is created from a blank form: the user enters its name, duration (1 to 366 days), and one
step per day. Nothing is prefilled. The programme becomes a normal *Objectif* with one *Jalon*
(milestone) per user-defined day. Bundled reading packs remain available internally only to keep
programmes created by earlier versions readable.

## How it works

- **Day state is the milestone.** Ticking a step sets its `jalon` done, so the progress bar,
  donuts and the *Weekly journal* of Sprint 2 reflect it with no parallel progress system. When all
  planned days are done the objective becomes `ATTEINT`; un-ticking a day sets it back to `EN_COURS`.
- **Accumulated time** lives in `programme_session` (a stopwatch on the screen, 1-1440 min per
  session, optional note up to 500 chars).
- **Missed days are carried over, not lost.** The current day is the first day not done yet; the
  screen shows "behind by N day(s)" instead of breaking the plan.
- **Streak** = consecutive days with activity (a day ticked or time recorded). Today is still open,
  and one missed day is bridged (`ProgrammeService.STREAK_GRACE_DAYS = 1`).
- **Atomic creation.** `ProgrammeDaoJdbc.create` inserts the objective, all milestones and the
  programme in one transaction; any failure rolls everything back.
- **Full user-plan CRUD.** The panel lists, creates, edits and deletes programmes. Editing preserves
  completion state for retained day numbers; shrinking the duration requires confirmation and
  removes milestones and time sessions for the removed days in the same transaction. The plan
  remains explicitly user-defined.
- **Milestone removal.** Ordinary objective milestones can be deleted and the remaining order is
  compacted. Programme-backed milestones are managed through the programme editor so the plan
  duration and its daily steps cannot drift apart.
- **Programme days are read-only elsewhere.** The milestones dialog of the Objectives screen shows
  programme days as read-only and points to the Programmes screen; `ObjectifService` refuses to
  add, edit or delete them.
- **Inline feedback.** Validation errors (empty name, invalid duration, wrong number of steps)
  are shown with `InlineMessage` next to the faulty field; the form keeps what was typed.

## Architecture

```mermaid
erDiagram
  OBJECTIF ||--o{ JALON : "one per day (existing)"
  OBJECTIF ||--|| PROGRAMME : "backs"
  PROGRAMME ||--o{ PROGRAMME_SESSION : "accumulated time"
```

| Layer | Class |
|---|---|
| Migration | `V10__programmes.sql` (`programme`, `programme_session`, CHECK constraints, indexes) |
| Model | `Programme`, `ProgrammeType`, `ProgrammeSession` |
| DAO | `ProgrammeDao`, `ProgrammeDaoJdbc` (every query scoped by `user_id`) |
| Pure logic | `ReadingPlan` (legacy pack loading and carry-over), `StreakCalculator` |
| Service | `ProgrammeService` (wired in `AppController`) |
| UI | `ProgrammesPanel` (DB work in `SwingWorker`, timer is a `javax.swing.Timer`, layout with `ViewportWidthPanel` and `WrapLayout`) |
| Data | `src/main/resources/packs/*.json` (adding a pack needs no logic change) |

Deviation from the original plan: there is **no `jour_courant` column**. The current day is derived
from the milestones, so it cannot drift out of sync.

## Security notes

- Pack ids are validated against `[a-z0-9]+(-[a-z0-9]+)*` before touching the classpath
  (no path traversal) and a pack's `id` must match its file name.
- All DAO reads/writes are scoped by `user_id`; one profile cannot read, tick, time or delete
  another's programme (covered by tests).
- No new network access, no new dependencies, no secrets.

## Verification

- `ProgrammeServiceTest` runs against the real Flyway migrations V1 to V10; `StreakCalculatorTest`,
  `ReadingPlanTest`, `MilestoneEditingTest` (programme days refused), `ProgrammeMessagesTest`
  (FR and EN key parity) and `ProgrammesPanelMessagesTest` cover the rest.
- `mvn -B clean verify` runs the whole suite (212 tests in version 1.1.0).
- `docs/screenshots/reference/programmes-clair.png` and `programmes-sombre.png` show the screen
  in both themes.

## Known limitations / follow-ups

- Legacy reading-pack references should be checked against the reader's own source material.
- Time sessions are not yet shown in the Weekly journal (ticked days are).
- No daily reminder yet (planned via `NotificationService`).
